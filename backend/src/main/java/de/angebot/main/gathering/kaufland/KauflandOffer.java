package de.angebot.main.gathering.kaufland;

import de.angebot.main.enities.discounters.Kaufland;
import de.angebot.main.gathering.common.BrowserHttpClient;
import de.angebot.main.gathering.common.Gathering;
import de.angebot.main.gathering.common.GatheringException;
import de.angebot.main.repositories.discounters.KauflandRepo;
import de.angebot.main.utils.PriceInfo;
import de.angebot.main.utils.SaveUtil;
import de.angebot.main.utils.Utils;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sammelt die Wochenangebote von filiale.kaufland.de.
 * <p>
 * Die Übersichtsseite enthält alle Angebote direkt im HTML, gruppiert in Abschnitte
 * ({@code .k-product-section}) mit Kategorie und Gültigkeit ("Gültig vom 30.11. bis 05.12.").
 * Gelesen werden die laufende Woche ({@code kloffer-week=current}) und – sobald veröffentlicht –
 * die nächste ({@code kloffer-week=next}). Der Abschnitt "Topartikel" wiederholt nur Angebote
 * anderer Kategorien und wird übersprungen.
 */
@Slf4j
@Component("kaufland")
public class KauflandOffer extends Gathering {

    private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})?");
    private static final Pattern PRICE = Pattern.compile("(\\d+)[.,](\\d{2})");
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private final KauflandRepo kauflandRepo;
    private final BrowserHttpClient httpClient;
    private final SaveUtil saveUtil;
    private final String offersUrl;

    public KauflandOffer(KauflandRepo kauflandRepo,
                         BrowserHttpClient httpClient,
                         SaveUtil saveUtil,
                         @Value("${kaufland.offersUrl:https://filiale.kaufland.de/angebote/uebersicht.html}") String offersUrl) {
        this.kauflandRepo = kauflandRepo;
        this.httpClient = httpClient;
        this.saveUtil = saveUtil;
        this.offersUrl = offersUrl;
    }

    @Override
    public int startGathering() {
        LocalDate today = LocalDate.now(ZONE);
        Set<String> seen = new HashSet<>();
        int read = 0;
        int saved = 0;
        List<String> errors = new ArrayList<>();

        for (String week : List.of("current", "next")) {
            String url = offersUrl + "?kloffer-week=" + week;
            List<Kaufland> offers;
            try {
                offers = parseOffers(Jsoup.parse(httpClient.getHtml(url, Map.of()), url), url, today);
            } catch (GatheringException e) {
                errors.add(e.getMessage());
                log.error("Kaufland-Woche '{}' konnte nicht geladen werden: {}", week, e.getMessage());
                continue;
            }
            log.info("Kaufland Woche '{}': {} Angebote gelesen.", week, offers.size());
            read += offers.size();
            for (Kaufland offer : offers) {
                String key = offer.getProduktMaker() + "|" + offer.getProduktName() + "|" + offer.getProduktPrise()
                        + "|" + offer.getVonDate();
                if (!seen.add(key) || exists(offer)) {
                    continue;
                }
                saveUtil.saveProduktMaker(offer.getProduktMaker());
                offer.setImageLink(downloadImage(offer));
                kauflandRepo.save(offer);
                saved++;
            }
        }

        if (read == 0) {
            throw new GatheringException(errors.isEmpty()
                    ? "Keine Kaufland-Angebote gefunden – Seitenstruktur geändert?"
                    : errors.get(0));
        }
        log.info("Kaufland: {} Angebote gelesen, {} neu gespeichert.", read, saved);
        return saved;
    }

    /** Liest alle Angebote einer Übersichtsseite. Bilder werden hier noch nicht geladen. */
    List<Kaufland> parseOffers(Document document, String url, LocalDate today) {
        List<Kaufland> offers = new ArrayList<>();
        for (Element section : document.select(".k-product-section")) {
            Element header = section.selectFirst(".k-product-section__header");
            if (header == null) {
                continue;
            }
            String category = text(header.selectFirst(".k-product-section__headline"));
            if (category.isEmpty() || category.contains("Topartikel")) {
                continue;
            }
            LocalDate[] validity = parseValidity(text(header.selectFirst(".k-product-section__subheadline")), today);

            for (Element tile : section.select(".k-product-tile")) {
                Kaufland offer = parseTile(tile, category, validity, url);
                if (offer != null) {
                    offers.add(offer);
                }
            }
        }
        return offers;
    }

    private Kaufland parseTile(Element tile, String category, LocalDate[] validity, String url) {
        String title = text(tile.selectFirst(".k-product-tile__title"));
        String subtitle = text(tile.selectFirst(".k-product-tile__subtitle"));
        Element normal = tile.selectFirst(".k-product-tile__pricetags-normal .k-price-tag");
        Element loyalty = tile.selectFirst(".k-product-tile__pricetags-loyalty .k-price-tag");
        String normalPrice = price(normal, ".k-price-tag__price");
        String loyaltyPrice = price(loyalty, ".k-price-tag__price");
        String price = normalPrice.isEmpty() ? loyaltyPrice : normalPrice;
        if (title.isEmpty() || price.isEmpty()) {
            return null;
        }

        Kaufland offer = new Kaufland();
        // "EHRMANN" + "Almighurt": Titel ist die Marke, Untertitel das Produkt
        if (subtitle.isEmpty()) {
            offer.setProduktName(title);
            offer.setProduktMaker("");
        } else {
            offer.setProduktName(subtitle);
            offer.setProduktMaker(title);
        }
        offer.setProduktPrise(price);
        offer.setProduktRegularPrise(price(normalPrice.isEmpty() ? loyalty : normal, ".k-price-tag__old-price-line-through"));
        if (normalPrice.isEmpty()) {
            offer.setProduktDescription("Nur mit Kaufland Card XTRA");
        } else if (!loyaltyPrice.isEmpty()) {
            offer.setProduktDescription("Mit Kaufland Card XTRA: " + loyaltyPrice.replace('.', ',') + " €");
        }
        offer.setMenge(PriceInfo.menge(text(tile.selectFirst(".k-product-tile__unit-price"))));
        offer.setGrundpreis(PriceInfo.grundpreisAusGleichung(text(tile.selectFirst(".k-product-tile__base-price"))));
        offer.setKategorie(category);
        offer.setVonDate(validity[0]);
        offer.setBisDate(validity[1]);
        offer.setUrl(url);
        Element image = tile.selectFirst("img.k-product-tile__main-image");
        offer.setImageLink(image == null ? "" : image.attr("src"));
        return offer;
    }

    /**
     * "Gültig vom 30.11. bis 05.12." → [30.11., 05.12.], "Gültig am 30.11." → [30.11., 30.11.].
     * Das Jahr fehlt auf der Seite und wird so gewählt, dass das Datum am nächsten an {@code today} liegt
     * (wichtig um den Jahreswechsel).
     */
    LocalDate[] parseValidity(String text, LocalDate today) {
        List<LocalDate> dates = new ArrayList<>();
        Matcher matcher = DATE.matcher(text);
        while (matcher.find()) {
            int day = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            try {
                if (matcher.group(3) != null) {
                    int year = Integer.parseInt(matcher.group(3));
                    dates.add(LocalDate.of(year < 100 ? 2000 + year : year, month, day));
                } else {
                    dates.add(nearestDate(day, month, today));
                }
            } catch (RuntimeException e) {
                log.warn("Kaufland-Datum '{}' konnte nicht gelesen werden.", matcher.group());
            }
        }
        if (dates.isEmpty()) {
            return new LocalDate[]{Utils.getNextMonday(), Utils.getNextSaturday()};
        }
        return new LocalDate[]{dates.get(0), dates.get(dates.size() - 1)};
    }

    public static LocalDate nearestDate(int day, int month, LocalDate today) {
        LocalDate candidate = LocalDate.of(today.getYear(), month, day);
        if (candidate.isBefore(today.minusMonths(6))) {
            return candidate.plusYears(1);
        }
        if (candidate.isAfter(today.plusMonths(6))) {
            return candidate.minusYears(1);
        }
        return candidate;
    }

    private static String price(Element priceTag, String selector) {
        if (priceTag == null) {
            return "";
        }
        Matcher matcher = PRICE.matcher(text(priceTag.selectFirst(selector)));
        return matcher.find() ? new BigDecimal(matcher.group(1) + "." + matcher.group(2)).toPlainString() : "";
    }

    private boolean exists(Kaufland offer) {
        return kauflandRepo.existsByProduktNameAndProduktMakerAndProduktPriseAndVonDate(
                offer.getProduktName(), offer.getProduktMaker(), offer.getProduktPrise(), offer.getVonDate());
    }

    private String downloadImage(Kaufland offer) {
        String url = offer.getImageLink();
        if (!StringUtils.hasText(url)) {
            return "";
        }
        try {
            byte[] image = httpClient.getBytes(url, Map.of());
            String name = url.substring(url.lastIndexOf('/') + 1) + "." + imageExtension(image);
            return Utils.saveImage(image, "kaufland", offer.getBisDate(), name);
        } catch (GatheringException e) {
            log.warn("Kaufland-Bild nicht geladen: {}", e.getMessage());
            return "";
        }
    }

    /** Die Bild-URLs haben keine Endung – Format anhand der ersten Bytes bestimmen. */
    public static String imageExtension(byte[] data) {
        if (data.length > 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
            return "jpg";
        }
        if (data.length > 8 && data[0] == (byte) 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            return "png";
        }
        if (data.length > 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "webp";
        }
        if (data.length > 12 && data[4] == 'f' && data[5] == 't' && data[6] == 'y' && data[7] == 'p'
                && data[8] == 'a' && data[9] == 'v' && data[10] == 'i') {
            return "avif";
        }
        return "jpg";
    }

    private static String text(Element element) {
        return element == null ? "" : element.text().replace(' ', ' ').trim();
    }

    @Override
    public String getDiscountName() {
        return "Kaufland";
    }
}
