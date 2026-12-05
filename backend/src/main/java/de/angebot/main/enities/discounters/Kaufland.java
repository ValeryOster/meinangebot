package de.angebot.main.enities.discounters;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Angebot von Kaufland (filiale.kaufland.de). */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class Kaufland extends DiscounterOffer {

    private String produktName;
    private String produktMaker;
    private String produktPrise;
    private String produktRegularPrise;
    /** z. B. "Nur mit Kaufland Card XTRA" oder "Mit Kaufland Card XTRA: 1,66 €" */
    private String produktDescription;
    /** Packungsgröße, z. B. "150 g Becher" */
    private String menge;
    /** Grundpreis, z. B. "1 kg = 1,94 €" */
    private String grundpreis;
    private String imageLink;
    private LocalDate vonDate;
    private LocalDate bisDate;
    private String kategorie;
    private String url;

    @Transient
    @JsonProperty
    private String discounterName = "Kaufland";
}
