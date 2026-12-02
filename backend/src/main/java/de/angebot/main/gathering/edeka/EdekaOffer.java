package de.angebot.main.gathering.edeka;

import de.angebot.main.enities.discounters.Edeka;
import de.angebot.main.gathering.common.BrowserHttpClient;
import de.angebot.main.gathering.common.Gathering;
import de.angebot.main.gathering.common.GatheringException;
import de.angebot.main.gathering.kaufland.KauflandOffer;
import de.angebot.main.repositories.discounters.EdekaRepo;
import de.angebot.main.utils.PriceInfo;
import de.angebot.main.utils.Utils;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sammelt die Wochenangebote von edeka.de.
 * <p>
 * Die frühere JSON-API ({@code /api/offers}) liefert HTTP 403. Die Angebotsseiten sind aber vollständig
 * serverseitig gerendert: jedes Angebot ist ein {@code <article data-tracking-event="…">}, dessen
 * Tracking-JSON Name, Kategorie, Preis, Rabatt und Ablaufdatum enthält. Preise ("Festpreis von 0.69€",
 * "App Preis von 0.59€", "Rabattierter Preis von 0.69€"), Menge und Grundpreis stehen im Text der Kachel.
 * <p>
 * Quelle: mit {@code edeka.marketId} die Seite des Marktes ({@code /maerkte/<id>/angebote/}, alle
 * Marktangebote), sonst die bundesweiten Angebote ({@code /angebote/}, nur Superknüller).
 */
@Slf4j
@Component("edeka")
public class EdekaOffer extends Gathering {

    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})?");
    private static final Pattern APP_PRICE = Pattern.compile("App[- ]Preis von\\s*(\\d+[.,]\\d{2})");
    private static final Pattern NORMAL_PRICE = Pattern.compile("(?:Rabattierter Preis|Festpreis) von\\s*(\\d+[.,]\\d{2})");
    private static final Pattern NORMALPREIS = Pattern.compile("Normalpreis:\\s*(?:bis zu\\s*)?€\\s*(\\d+[.,]\\d{2})");
    /** "1kg = € 1,00", "1 l = € 2,98", "1kg = € 41,92 - € 11,85", "100 g = 1,11 €" */
    private static final Pattern GRUNDPREIS = Pattern.compile(
            "(?i)(1\\s*kg|1\\s*l|100\\s*g|100\\s*ml)\\s*=\\s*(?:€\\s*(\\d+[.,]\\d{2})(?:\\s*-\\s*€\\s*(\\d+[.,]\\d{2}))?|(\\d+[.,]\\d{2})\\s*€)");
    /** "125g", "400 ml", "75 - 100 g", "4 x 20 g", "0,25l", "150 ml / 250 ml", "16 - 36 St." */
    private static final Pattern MENGE = Pattern.compile(
            "(?iu)(?<![\\d.,])(\\d+(?:[.,]\\d+)?\\s*(?:-\\s*\\d+(?:[.,]\\d+)?\\s*)?(?:x\\s*\\d+(?:[.,]\\d+)?\\s*)?"
                    + "(?:kg|g|ml|cl|Liter|l|St\\.|Stück|Stk\\.?)(?![\\p{L}])(?:\\s*-\\s*\\d+(?:[.,]\\d+)?\\s*(?:kg|g|ml|l)(?![\\p{L}]))?(?:\\s*/\\s*\\d+(?:[.,]\\d+)?\\s*(?:kg|g|ml|l)(?![\\p{L}]))?)");
    private static final Pattern ZAHL_EINHEIT = Pattern.compile("(?iu)(\\d)\\s*(kg|g|ml|cl|Liter|l|St\\.|Stück|Stk\\.?)(?![\\p{L}])");

    private final EdekaRepo edekaRepo;
    private final BrowserHttpClient httpClient;
    private final String offersUrl;

    public EdekaOffer(EdekaRepo edekaRepo,
                      BrowserHttpClient httpClient,
                      @Value("${edeka.offersUrl:https://www.edeka.de/angebote/}") String offersUrl,
                      @Value("${edeka.marketId:}") String marketId) {
        this.edekaRepo = edekaRepo;
        this.httpClient = httpClient;
        this.offersUrl = StringUtils.hasText(marketId)
                ? "https://www.edeka.de/maerkte/" + marketId.trim() + "/angebote/"
                : offersUrl;
    }

    @Override
    public int startGathering() {
        String html = httpClient.getHtml(offersUrl, Map.of());
        List<Edeka> offers = parseOffers(Jsoup.parse(html, offersUrl), offersUrl, LocalDate.now(ZONE));
        if (offers.isEmpty()) {
            throw new GatheringException("Keine Edeka-Angebote auf " + offersUrl + " gefunden – Seitenstruktur geändert?");
        }

        int saved = 0;
        for (Edeka offer : offers) {
            if (edekaRepo.existsByProduktNameAndProduktPriseAndVonDate(
                    offer.getProduktName(), offer.getProduktPrise(), offer.getVonDate())) {
                continue;
            }
            offer.setImageLink(downloadImage(offer));
            edekaRepo.save(offer);
            saved++;
        }
        log.info("Edeka ({}): {} Angebote gelesen, {} neu gespeichert.", offersUrl, offers.size(), saved);
        return saved;
    }

    /** Liest alle Angebote einer Angebotsseite. Bilder werden hier noch nicht geladen. */
    List<Edeka> parseOffers(Document document, String url, LocalDate today) {
        LocalDate[] validity = parseValidity(document);
        Set<String> seen = new HashSet<>();
        List<Edeka> offers = new ArrayList<>();
        for (Element article : document.select("article[data-tracking-event]")) {
            Edeka offer = parseArticle(article, validity, url, today);
            if (offer != null && seen.add(offer.getProduktName() + "|" + offer.getProduktPrise())) {
                offers.add(offer);
            }
        }
        return offers;
    }

    private Edeka parseArticle(Element article, LocalDate[] validity, String url, LocalDate today) {
        JsonNode tracking = tracking(article.attr("data-tracking-event"));
        String name = tracking.path("promotion_item_name").asString("");
        if (name.isBlank()) {
            Element link = article.selectFirst("a[href^=#angebot-]");
            name = link == null ? "" : text(link).replaceFirst("^Angebot:\\s*", "");
        }
        String priceText = text(article.select("span"));
        String appPrice = first(APP_PRICE, priceText);
        String normalPrice = first(NORMAL_PRICE, priceText);
        String price = normalPrice.isEmpty() ? appPrice : normalPrice;
        if (name.isBlank() || price.isEmpty()) {
            return null; // z. B. reine PAYBACK-Punkte-Aktion ohne Aktionspreis
        }

        Element paragraph = article.selectFirst("p");
        String description = paragraph == null ? "" : text(paragraph);

        Edeka offer = new Edeka();
        offer.setProduktName(name.trim());
        offer.setProduktMaker("");
        offer.setProduktPrise(price);
        offer.setProduktRegularPrise(regularPrice(tracking, description, price));
        offer.setProduktDescription(hinweis(appPrice, normalPrice, article));
        offer.setMenge(menge(description));
        offer.setGrundpreis(grundpreis(description));
        offer.setKategorie(kategorie(tracking));

        Element start = article.selectFirst("strong");
        LocalDate von = validity[0];
        if (start != null && text(start).startsWith("ab")) {
            Matcher matcher = DATE.matcher(text(start));
            if (matcher.find()) {
                von = KauflandOffer.nearestDate(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)), today);
            }
        }
        LocalDate bis = validity[1] != null ? validity[1] : expiration(tracking);
        offer.setVonDate(von != null ? von : Utils.getNextMonday());
        offer.setBisDate(bis != null ? bis : Utils.getNextSaturday());
        offer.setUrl(url);
        Element image = article.selectFirst("img[src*=offer-images]");
        offer.setImageLink(image == null ? "" : image.attr("abs:src"));
        return offer;
    }

    /** "Gültig vom 30.11.2026 bis zum 05.12.2026." → [30.11.2026, 05.12.2026], sonst [null, null]. */
    static LocalDate[] parseValidity(Document document) {
        for (Element p : document.select("p")) {
            String text = text(p);
            if (!text.startsWith("Gültig vom")) {
                continue;
            }
            List<LocalDate> dates = new ArrayList<>();
            Matcher matcher = DATE.matcher(text);
            while (matcher.find()) {
                if (matcher.group(3) != null) {
                    dates.add(LocalDate.of(Integer.parseInt(matcher.group(3)),
                            Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(1))));
                }
            }
            if (dates.size() >= 2) {
                return new LocalDate[]{dates.get(0), dates.get(dates.size() - 1)};
            }
        }
        return new LocalDate[]{null, null};
    }

    /**
     * Normalpreis: Tracking-Preis + Rabatt (Rabatt ist ein Betrag in €), ersatzweise "Normalpreis: € 1,09"
     * aus der Beschreibung. Liegt er nicht über dem angezeigten Preis (Rabatt bezieht sich auf den App-Preis,
     * z. B. App 2,49 / ohne App 2,99 / "Normalpreis" 2,86), wird er weggelassen.
     */
    static String regularPrice(JsonNode tracking, String description, String shownPrice) {
        JsonNode discount = tracking.path("promotion_item_discount");
        JsonNode price = tracking.path("promotion_item_price");
        String regular;
        if (discount.isNumber() && price.isNumber() && discount.asDouble() > 0) {
            regular = BigDecimal.valueOf(price.asDouble()).add(BigDecimal.valueOf(discount.asDouble()))
                    // Rabatt ist ungenau (1.7849999999999997) – erst auf 4, dann auf 2 Stellen runden
                    .setScale(4, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP).toPlainString();
        } else {
            regular = first(NORMALPREIS, description);
        }
        if (regular.isEmpty() || new BigDecimal(regular).compareTo(new BigDecimal(shownPrice)) <= 0) {
            return "";
        }
        return regular;
    }

    private static String hinweis(String appPrice, String normalPrice, Element article) {
        List<String> parts = new ArrayList<>();
        if (!appPrice.isEmpty() && normalPrice.isEmpty()) {
            parts.add("Nur mit EDEKA App");
        } else if (!appPrice.isEmpty()) {
            parts.add("Mit EDEKA App: " + appPrice.replace('.', ',') + " €");
        }
        Element payback = article.selectFirst("dl dt");
        if (payback != null && text(payback).contains("PAYBACK")) {
            parts.add(text(payback).replaceFirst("\\.$", ""));
        }
        return String.join(" · ", parts);
    }

    /** Menge aus der Beschreibung: "versch. Sorten, 125g" → "125 g", "…, Klasse I, Stück" → "Stück". */
    static String menge(String description) {
        // Grundpreis- und Pfandangaben enthalten ebenfalls Zahlen mit Einheit – vorher abschneiden
        String text = GRUNDPREIS.matcher(description).replaceAll("");
        Matcher matcher = MENGE.matcher(text);
        if (matcher.find()) {
            String menge = ZAHL_EINHEIT.matcher(matcher.group(1).trim()).replaceAll("$1 $2");
            return PriceInfo.menge(menge.replaceAll("\\s+", " ").replace("St.", "Stück"));
        }
        for (String part : description.split(",")) {
            if (part.trim().equalsIgnoreCase("Stück")) {
                return "Stück";
            }
        }
        return "";
    }

    /** "…, 1kg = € 1,00" → "1 kg = 1,00 €"; Spannen "1kg = € 41,92 - € 11,85" → "1 kg = 11,85 - 41,92 €". */
    static String grundpreis(String description) {
        Matcher matcher = GRUNDPREIS.matcher(description);
        if (!matcher.find()) {
            return "";
        }
        String unit = matcher.group(1).replaceAll("\\s+", "").replaceAll("(?i)^(\\d+)(kg|g|ml|l)$", "$1 $2").toLowerCase(Locale.GERMAN);
        BigDecimal value = zahl(matcher.group(2) != null ? matcher.group(2) : matcher.group(4));
        if (matcher.group(3) == null) {
            return PriceInfo.grundpreis(unit, value);
        }
        BigDecimal other = zahl(matcher.group(3));
        String von = PriceInfo.grundpreis(unit, value.min(other)).replace(" €", "");
        String bis = PriceInfo.grundpreis(unit, value.max(other));
        return von + " - " + bis.substring(bis.indexOf('=') + 2);
    }

    private static String kategorie(JsonNode tracking) {
        String category = tracking.path("promotion_item_category").asString("");
        if (category.isBlank() || category.equals("Sonstiges")) {
            String type = tracking.path("promotion_item_type").asString("");
            return type.isBlank() ? "Angebote" : type;
        }
        return category;
    }

    private static LocalDate expiration(JsonNode tracking) {
        String value = tracking.path("promotion_item_expiration_date").asString("");
        try {
            return value.isBlank() ? null : OffsetDateTime.parse(value).toLocalDate();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Das Attribut ist {@code ["show_promotion", {...}]} – geliefert wird das Objekt. */
    private static JsonNode tracking(String raw) {
        try {
            JsonNode node = JSON.readTree(raw);
            return node.isArray() && node.size() > 1 ? node.get(1) : JSON.createObjectNode();
        } catch (JacksonException e) {
            return JSON.createObjectNode();
        }
    }

    private String downloadImage(Edeka offer) {
        String url = offer.getImageLink();
        if (!StringUtils.hasText(url)) {
            return "";
        }
        try {
            byte[] image = httpClient.getBytes(url, Map.of());
            String path = url.replaceFirst("\\?.*$", "");
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (!name.matches("(?i).+\\.(png|jpe?g|webp|avif)$")) {
                name = name + "." + KauflandOffer.imageExtension(image);
            }
            return Utils.saveImage(image, "edeka", offer.getBisDate(), name);
        } catch (GatheringException e) {
            log.warn("Edeka-Bild nicht geladen: {}", e.getMessage());
            return "";
        }
    }

    private static String first(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? new BigDecimal(matcher.group(1).replace(',', '.')).toPlainString() : "";
    }

    private static BigDecimal zahl(String value) {
        return new BigDecimal(value.replace(',', '.'));
    }

    private static String text(Element element) {
        return element == null ? "" : element.text().replace('\u00A0', ' ').trim();
    }

    private static String text(org.jsoup.select.Elements elements) {
        return elements.text().replace('\u00A0', ' ');
    }

    @Override
    public String getDiscountName() {
        return "Edeka";
    }
}
