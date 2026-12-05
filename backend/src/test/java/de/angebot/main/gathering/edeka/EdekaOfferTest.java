package de.angebot.main.gathering.edeka;

import de.angebot.main.enities.discounters.Edeka;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EdekaOfferTest {

    private static final String URL = "https://www.edeka.de/maerkte/214874/angebote/";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private static List<Edeka> offers;

    @BeforeAll
    static void parseFixture() throws IOException {
        try (InputStream in = EdekaOfferTest.class.getResourceAsStream("/edeka/markt-angebote.html")) {
            Document document = Jsoup.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), URL);
            offers = new EdekaOffer(null, null, "https://www.edeka.de/angebote/", "214874")
                    .parseOffers(document, URL, TODAY);
        }
    }

    private static Edeka offer(String name) {
        return offers.stream().filter(o -> o.getProduktName().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("Angebot fehlt: " + name));
    }

    @Test
    void liestAlleAngeboteMitPreis() {
        // 9 Kacheln, "Maggi Fix" ist nur eine PAYBACK-Punkte-Aktion ohne Preis
        assertEquals(8, offers.size());
        assertTrue(offers.stream().noneMatch(o -> o.getProduktName().equals("Maggi Fix")));
    }

    @Test
    void festpreisOhneRabatt() {
        Edeka gurke = offer("Salatgurke");
        assertEquals("0.69", gurke.getProduktPrise());
        assertEquals("", gurke.getProduktRegularPrise());
        assertEquals("Stück", gurke.getMenge());
        assertEquals("Superknüller", gurke.getKategorie());
        assertEquals(LocalDate.of(2026, 11, 30), gurke.getVonDate());
        assertEquals(LocalDate.of(2026, 12, 5), gurke.getBisDate());
        assertEquals("https://offer-images.api.edeka/73e9311d-d13b-4a3e-811d-6679820d8479_gurken.png?imwidth=360",
                gurke.getImageLink());
        assertEquals(URL, gurke.getUrl());
    }

    @Test
    void appPreisAlsHinweisRabattierterPreisAlsPreis() {
        Edeka milch = offer("Müller Müllermilch");
        assertEquals("0.69", milch.getProduktPrise());
        assertEquals("1.26", milch.getProduktRegularPrise());
        assertEquals("Mit EDEKA App: 0,59 €", milch.getProduktDescription());
        assertEquals("400 ml", milch.getMenge());
        assertEquals("Molkerei & Käse", milch.getKategorie());
    }

    @Test
    void startdatumAusKachel() {
        Edeka butter = offer("Weihenstephan Tafelbutter oder Die Streichzarte");
        assertEquals(LocalDate.of(2026, 12, 3), butter.getVonDate());
        assertEquals("1.19", butter.getProduktPrise());
        assertEquals("2.98", butter.getProduktRegularPrise());
        assertEquals("250 g", butter.getMenge());
    }

    @Test
    void nurAppPreisMitGrundpreis() {
        Edeka zitronen = offer("Zitronen");
        assertEquals("0.50", zitronen.getProduktPrise());
        assertEquals("Nur mit EDEKA App", zitronen.getProduktDescription());
        assertEquals("500 g", zitronen.getMenge());
        assertEquals("1 kg = 1,00 €", zitronen.getGrundpreis());
        assertEquals(LocalDate.of(2026, 12, 1), zitronen.getVonDate());
    }

    @Test
    void paybackHinweis() {
        Edeka toasty = offer("Tillman's Toasty");
        assertEquals("3.99", toasty.getProduktPrise());
        assertEquals("Mit PAYBACK 50 Extra Punkte sammeln", toasty.getProduktDescription());
        assertEquals("280 g", toasty.getMenge());
        assertEquals("16 - 36 Stück", offer("Pampers Windeln Baby-Dry").getMenge());
        Edeka taft = offer("Taft Haarspray, -lack oder -schaum");
        assertEquals("150 ml / 250 ml", taft.getMenge());
        assertEquals("2.99", taft.getProduktPrise());
        // Edekas "Normalpreis" 2,86 liegt unter dem Preis ohne App – nicht anzeigen
        assertEquals("", taft.getProduktRegularPrise());
    }

    @Test
    void mengeUndGrundpreisAusBeschreibung() {
        assertEquals("4 x 20 g", EdekaOffer.menge("25 % - 52 % Fett i. Tr., 4 x 20 g"));
        assertEquals("75 - 100 g", EdekaOffer.menge("versch. Sorten, 75 - 100 g"));
        assertEquals("26 g - 92 g", EdekaOffer.menge("versch. Sorten, 26g - 92g, Normalpreis: € 1,09, 1kg = € 41,92 - € 11,85"));
        assertEquals("0,25 l", EdekaOffer.menge("versch. Sorten, taurin- und koffeinhaltig, 0,25l (zzgl. € 0,25 Pfand)"));
        assertEquals("2,3 kg", EdekaOffer.menge("aus Spanien oder Griechenland, Klasse I, 2,3kg"));
        assertEquals("", EdekaOffer.menge("versch. Sorten"));
        assertEquals("0,75 Liter", EdekaOffer.menge("verschiedene Sorten oder Alkoholfrei, 0,75 Liter Flasche"));
        assertEquals("20 x 0,5 Liter", EdekaOffer.menge("Je nach Verfügbarkeit des Marktes., 20 x 0,5 Liter Kasten + 3,10 Pfand"));
        assertEquals("Stück", EdekaOffer.menge("aus Deutschland, mind. 1,50 m hoch, Stück"));
        assertEquals("100 g = 1,11 €", EdekaOffer.grundpreis("entbeint auch in gewürzt erhältlich, 100 g = 1,11 €, 100 g"));
        assertEquals("1 kg = 11,85 - 41,92 €", EdekaOffer.grundpreis("26g - 92g, Normalpreis: € 1,09, 1kg = € 41,92 - € 11,85"));
        assertEquals("1 l = 2,98 €", EdekaOffer.grundpreis("0,75 l, 1 l = € 2,98"));
        assertFalse(EdekaOffer.grundpreis("versch. Sorten, 125g").length() > 0);
    }
}
