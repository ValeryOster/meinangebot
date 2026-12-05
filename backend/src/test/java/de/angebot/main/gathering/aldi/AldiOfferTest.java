package de.angebot.main.gathering.aldi;

import de.angebot.main.enities.offers.Offer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Ausschnitt im Format von aldi-nord.de (apiData → OFFER_GET), Stand Dezember 2026. */
class AldiOfferTest {

    private static final String RESPONSE = """
            ["OFFER_GET", {"req": {"locale": "de", "week": "current"}, "res": {
              "algoliaDataMap": {
                "331": {"name": "Wildspezialitäten", "objectID": "331", "salesUnit": "300-g-Dose",
                        "productSlug": "wildspezialitaeten-331",
                        "currentPrice": {"priceValue": 3.69, "strikePrice": {"strikePriceValue": 4.49},
                                         "basePrice": [{"basePriceValue": 12.3, "basePriceScale": "kg"}],
                                         "validFrom": 1795993200, "validUntil": 1796511599},
                        "assets": [{"type": "primary", "url": "https://example.org/wild.jpg"}]},
                "332": {"name": "Limo", "objectID": "332", "salesUnit": "0,75-L-Flasche",
                        "currentPrice": {"priceValue": 0.99,
                                         "basePrice": [{"basePriceValue": 1.32, "basePriceScale": "Liter"}]}},
                "333": {"name": "Kasländer", "objectID": "333", "salesUnit": "Packung",
                        "currentPrice": {"priceValue": 1.69,
                                         "basePrice": [{"basePriceValue": 9.66, "basePriceScale": "kg"},
                                                       {"basePriceValue": 8.45, "basePriceScale": "kg"}]}}
              },
              "categories": [{"title": "Ab Montag", "startDate": "2026-11-30", "endDate": "2026-12-05",
                              "content": [{"title": "Lebensmittel", "productIds": ["331", "332", "333"]}]}]
            }}]
            """;

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final AldiOffer aldiOffer = new AldiOffer(mapper, null, null);

    @Test
    void parsesPriceWeightAndBasePrice() {
        JsonNode node = mapper.readTree(RESPONSE);
        List<Offer> offers = aldiOffer.parseOffers(List.of(node)).stream()
                .map(aldiOffer::normalizeOffer)
                .flatMap(Optional::stream)
                .toList();

        assertThat(offers).hasSize(3);

        Offer wild = offers.get(0);
        assertThat(wild.getTitle()).isEqualTo("Wildspezialitäten");
        assertThat(wild.getCurrentPrice()).isEqualByComparingTo(new BigDecimal("3.69"));
        assertThat(wild.getOriginalPrice()).isEqualByComparingTo(new BigDecimal("4.49"));
        assertThat(wild.getMenge()).isEqualTo("300 g Dose");
        assertThat(wild.getGrundpreis()).isEqualTo("1 kg = 12,30 €");
        assertThat(wild.getValidFrom()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(wild.getCategory()).isEqualTo("Lebensmittel");
        assertThat(wild.getImageUrl()).isEqualTo("https://example.org/wild.jpg");

        assertThat(offers.get(1).getMenge()).isEqualTo("0,75 L Flasche");
        assertThat(offers.get(1).getGrundpreis()).isEqualTo("1 l = 1,32 €");

        assertThat(offers.get(2).getMenge()).isEqualTo("Packung");
        assertThat(offers.get(2).getGrundpreis()).isEqualTo("1 kg = 9,66 € / 1 kg = 8,45 €");
    }
}
