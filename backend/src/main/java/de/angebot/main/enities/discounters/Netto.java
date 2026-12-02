package de.angebot.main.enities.discounters;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Entity;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class Netto extends DiscounterOffer {

    private String produktName;
    private String produktMaker;
    private String produktPrise;
    private String produktRegularPrise;
    /** Packungsgröße, z. B. "150 g" oder "1 kg Packung" */
    private String menge;
    /** Grundpreis, z. B. "1 kg = 11,93 €" */
    private String grundpreis;
    private String produktDescription;
    private String imageLink;
    private LocalDate vonDate;
    private LocalDate bisDate;
    private String kategorie;
    private String url;

    @Transient
    @JsonProperty
    private String discounterName = "Netto";
}
