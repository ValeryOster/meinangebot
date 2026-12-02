package de.angebot.main.gathering.penny;


import de.angebot.main.enities.discounters.Penny;
import de.angebot.main.gathering.common.Gathering;
import de.angebot.main.gathering.common.GatheringException;
import de.angebot.main.repositories.discounters.PennyRepo;
import de.angebot.main.utils.SaveUtil;
import de.angebot.main.utils.PriceInfo;
import de.angebot.main.utils.Utils;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.time.temporal.WeekFields;

@Slf4j
@Setter
@Component("penny")
public class PennyOffer extends Gathering {

    @Autowired
    private SaveUtil saveUtil;
    @Value("${penny.mainUrl}")
    private String mainUrl;
    @Autowired
    private PennyRepo pennyRepo;
    @Autowired
    private PennyApiClient pennyApiClient;


    /**
     * Sammelt die laufende Angebotswoche und – falls Penny sie schon veröffentlicht hat – die nächste.
     * Penny stellt die Angebote der Folgewoche erst gegen Ende der Woche bereit; bis dahin antwortet die API mit 404.
     */
    @Override
    public int startGathering() {
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Berlin"));
        LocalDate currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        int saved = 0;
        int read = 0;
        for (LocalDate monday : List.of(currentMonday, currentMonday.plusWeeks(1))) {
            LocalDate saturday = monday.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
            if (saturday.isBefore(today)) {
                continue; // Woche ist schon vorbei (z. B. sonntags)
            }
            int year = monday.get(WeekFields.ISO.weekBasedYear());
            int week = monday.get(WeekFields.ISO.weekOfWeekBasedYear());
            List<PennyOfferDto> offers = pennyApiClient.fetchOffers(year, week);
            log.info("Penny KW {}-{}: {} Angebote gelesen.", year, week, offers.size());
            read += offers.size();
            saved += saveOffers(offers, monday, saturday);
        }

        if (read == 0) {
            throw new GatheringException("Keine Penny-Angebote gefunden (API nicht erreichbar oder leer, siehe Log).");
        }
        log.info("Penny: {} Angebote gelesen, {} neu gespeichert.", read, saved);
        return saved;
    }

    private int saveOffers(List<PennyOfferDto> offers, LocalDate startDate, LocalDate endDate) {
        int saved = 0;
        for (PennyOfferDto offer : offers) {
            if (saveIfNotExists(toPenny(offer, startDate, endDate))) {
                saved++;
            }
        }
        return saved;
    }

    private boolean saveIfNotExists(Penny penny) {
        boolean exists = pennyRepo.existsByProduktNameAndProduktMakerAndVonDateAndKategorie(
                penny.getProduktName(),
                penny.getProduktMaker(),
                penny.getVonDate(),
                penny.getKategorie()
        );
        if (exists) {
            log.info("Penny offer already exists and will be skipped: '{}' / '{}' / '{}' / '{}'",
                    penny.getProduktName(), penny.getProduktMaker(), penny.getVonDate(), penny.getKategorie());
            return false;
        }
        pennyRepo.save(penny);
        return true;
    }

    private String saveItemMaker(String strings) {
        if (!StringUtils.hasText(strings)) {
            return "";
        }
        saveUtil.saveProduktMaker(strings);
        return strings;
    }

    private Penny toPenny(PennyOfferDto offer, LocalDate startDate, LocalDate endDate) {
        Penny penny = new Penny();
        List<String> nameParts = Utils.splittToNameOrMaker(offer.getTitle());
        String productMaker = nameParts.get(0);
        String productName = nameParts.get(1).isBlank() ? offer.getTitle() : nameParts.get(1);
        String category = textPrettyPrint(offer.getCategory());

        penny.setVonDate(startDate);
        penny.setBisDate(endDate);
        penny.setImageLink(Utils.downloadImage(offer.getImageUrl(), "penny", endDate, ""));
        penny.setProduktMaker(saveItemMaker(productMaker));
        penny.setProduktName(productName);
        penny.setProduktPrise(offer.getPrice());
        penny.setProduktRegularPrise(offer.getRegularPrice());
        penny.setMenge(PriceInfo.menge(offer.getQuantity()));
        penny.setGrundpreis(PriceInfo.grundpreisAusGleichung(offer.getBasePrice()));
        penny.setKategorie(category);
        penny.setUrl(toAbsoluteUrl(offer.getLinkHref()));

        return penny;
    }

    /** "obst-und-gemuese" → "Obst und Gemuese" (Bindewörter bleiben klein). */
    static String textPrettyPrint(String kategorie) {
        if (!StringUtils.hasText(kategorie)) {
            return "";
        }
        List<String> connectors = List.of("und", "fuer", "seit");
        StringBuilder pretty = new StringBuilder();
        for (String word : kategorie.replace("-", " ").trim().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (pretty.length() > 0) {
                pretty.append(' ');
            }
            pretty.append(connectors.contains(word) ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return pretty.toString();
    }

    private String toAbsoluteUrl(String linkHref) {
        if (!StringUtils.hasText(linkHref)) {
            return "";
        }
        if (linkHref.startsWith("http")) {
            return linkHref;
        }
        return mainUrl + linkHref;
    }

    @Override
    public String getDiscountName() {
        return "Penny";
    }
}
