package de.angebot.main.enities.offers;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "offers")
@Data
@NoArgsConstructor
public class Offer {

    @Id
    @Column(length = 80, nullable = false)
    private String externalId;

    @Column(nullable = false, length = 50)
    private String retailer;

    @Column(nullable = false, length = 512)
    private String title;

    @Column(length = 4000)
    private String description;

    private BigDecimal currentPrice;

    private BigDecimal originalPrice;

    @Column(nullable = false, length = 3)
    private String currency = "EUR";

    @Column(length = 1000)
    private String imageUrl;

    private LocalDate validFrom;

    private LocalDate validTo;

    @Column(length = 255)
    private String category;

    @Column(nullable = false, length = 1000)
    private String sourceUrl;

    @Column(length = 255)
    private String brand;

    @Column(length = 32)
    private String ean;

    private Integer discountPercent;

    @Column(length = 128)
    private String actionWeek;

    /** Filialbezug, z. B. „nur in der Filiale“. */
    @Column(length = 255)
    private String storeBranch;

    /** CAMPAIGN oder LEAFLET. */
    @Column(length = 32)
    private String offerSource;

    /** UUID des Prospekts aus der Leaflets-API. */
    @Column(length = 64)
    private String leafletId;

    /** Prospektseite, auf der das Produkt verlinkt ist. */
    private Integer leafletPage;

    /** Packungsgröße, z. B. "300 g Dose" */
    private String menge;

    /** Grundpreis, z. B. "1 kg = 12,30 €" */
    private String grundpreis;

    @Basic(fetch = FetchType.LAZY)
    @Column(columnDefinition = "TEXT")
    private String rawJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
