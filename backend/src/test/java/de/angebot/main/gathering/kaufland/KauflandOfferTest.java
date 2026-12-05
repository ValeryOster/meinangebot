package de.angebot.main.gathering.kaufland;

import de.angebot.main.enities.discounters.Kaufland;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Prüft das Auslesen der Kaufland-Übersicht anhand eines echten Seitenausschnitts (ohne Netzwerk). */
class KauflandOfferTest {

    private static final String URL = "https://filiale.kaufland.de/angebote/uebersicht.html?kloffer-week=current";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private KauflandOffer kauflandOffer;
    private Document document;

    @BeforeEach
    void setUp() throws IOException {
        kauflandOffer = new KauflandOffer(null, null, null, "https://filiale.kaufland.de/angebote/uebersicht.html");
        try (InputStream html = getClass().getResourceAsStream("/kaufland/uebersicht.html")) {
            document = Jsoup.parse(html, StandardCharsets.UTF_8.name(), URL);
        }
    }

    @Test
    void parseOffers_skipsTopartikelAndReadsAllFields() {
        List<Kaufland> offers = kauflandOffer.parseOffers(document, URL, TODAY);

        assertThat(offers).extracting(Kaufland::getProduktName)
                .containsExactly("Ital./griech. Kiwi, lose", "Span. Orangen", "Bioland Naturjoghurt", "Haferdrink Barista");

        Kaufland kiwi = offers.get(0);
        assertThat(kiwi.getKategorie()).isEqualTo("Kaufland Card XTRA");
        assertThat(kiwi.getProduktPrise()).isEqualTo("0.29");
        assertThat(kiwi.getProduktRegularPrise()).isEqualTo("0.49");
        assertThat(kiwi.getProduktDescription()).isEqualTo("Nur mit Kaufland Card XTRA");
        assertThat(kiwi.getMenge()).isEqualTo("Stück");
        assertThat(kiwi.getVonDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(kiwi.getBisDate()).isEqualTo(LocalDate.of(2026, 11, 30));

        Kaufland orangen = offers.get(1);
        assertThat(orangen.getKategorie()).isEqualTo("Obst, Gemüse, Pflanzen");
        assertThat(orangen.getProduktMaker()).isEmpty();
        assertThat(orangen.getProduktPrise()).isEqualTo("2.49");
        assertThat(orangen.getProduktRegularPrise()).isEqualTo("3.49");
        assertThat(orangen.getMenge()).isEqualTo("1,5 kg Netz");
        assertThat(orangen.getGrundpreis()).isEqualTo("1 kg = 1,66 €");
        assertThat(orangen.getVonDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(orangen.getBisDate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(orangen.getImageLink()).isEqualTo("https://kaufland.media.schwarz/is/image/schwarz/00370629FRd");
        assertThat(orangen.getUrl()).isEqualTo(URL);

        Kaufland joghurt = offers.get(2);
        assertThat(joghurt.getProduktMaker()).isEqualTo("K-BIO");
        assertThat(joghurt.getProduktPrise()).isEqualTo("1.15");
        assertThat(joghurt.getProduktRegularPrise()).isEmpty();
        assertThat(joghurt.getMenge()).isEqualTo("500 g Becher");
        assertThat(joghurt.getGrundpreis()).isEqualTo("1 kg = 2,30 €");

        Kaufland oatly = offers.get(3);
        assertThat(oatly.getProduktMaker()).isEqualTo("OATLY");
        assertThat(oatly.getProduktPrise()).isEqualTo("1.79");
        assertThat(oatly.getProduktDescription()).isEqualTo("Mit Kaufland Card XTRA: 1,66 €");
        assertThat(oatly.getMenge()).isEqualTo("1 l Packg.");
    }

    @Test
    void parseValidity_chooseYearAroundNewYear() {
        assertThat(kauflandOffer.parseValidity("Gültig vom 29.12. bis 03.01.", LocalDate.of(2026, 12, 28)))
                .containsExactly(LocalDate.of(2026, 12, 29), LocalDate.of(2027, 1, 3));
        assertThat(kauflandOffer.parseValidity("Gültig vom 29.12. bis 03.01.", LocalDate.of(2027, 1, 2)))
                .containsExactly(LocalDate.of(2026, 12, 29), LocalDate.of(2027, 1, 3));
        assertThat(kauflandOffer.parseValidity("Gültig vom 30.11. bis 24.12.", TODAY))
                .containsExactly(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 24));
    }

    @Test
    void imageExtension_detectsFormat() {
        assertThat(KauflandOffer.imageExtension(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isEqualTo("jpg");
        assertThat(KauflandOffer.imageExtension("RIFF0000WEBPVP8 ".getBytes(StandardCharsets.US_ASCII))).isEqualTo("webp");
        assertThat(KauflandOffer.imageExtension("0000ftypavif0000".getBytes(StandardCharsets.US_ASCII))).isEqualTo("avif");
    }
}
