package de.angebot.main.gathering.penny;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PennyOfferDto {
    private final String title;
    private final String price;
    private final String regularPrice;
    /** z. B. "je 150 g" */
    private final String quantity;
    /** z. B. "(1 kg = 11.93)" */
    private final String basePrice;
    private final String imageUrl;
    private final String category;
    private final String linkHref;
}
