package de.angebot.main.utils;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Beispiele stammen aus den echten Daten von Penny, Aldi und Netto (Dezember 2026). */
class PriceInfoTest {

    @Test
    void menge_normalisiertPennyUndAldiAngaben() {
        assertThat(PriceInfo.menge("je 150 g")).isEqualTo("150 g");
        assertThat(PriceInfo.menge("je 1-kg-Packung")).isEqualTo("1 kg Packung");
        assertThat(PriceInfo.menge("je 1,5-kg-Jutesack")).isEqualTo("1,5 kg Jutesack");
        assertThat(PriceInfo.menge("0,75-L-Flasche")).isEqualTo("0,75 L Flasche");
        assertThat(PriceInfo.menge("300-g-Dose")).isEqualTo("300 g Dose");
        assertThat(PriceInfo.menge("500 g Netz")).isEqualTo("500 g Netz");
        assertThat(PriceInfo.menge("2-3 Stück")).isEqualTo("2-3 Stück");
        assertThat(PriceInfo.menge("  ")).isEmpty();
        assertThat(PriceInfo.menge(null)).isEmpty();
    }

    @Test
    void grundpreisAusGleichung_penny() {
        assertThat(PriceInfo.grundpreisAusGleichung("(1 kg = 11.93)")).isEqualTo("1 kg = 11,93 €");
        assertThat(PriceInfo.grundpreisAusGleichung("(1 l = 1.5)")).isEqualTo("1 l = 1,50 €");
        assertThat(PriceInfo.grundpreisAusGleichung("(100 g = 0.89)")).isEqualTo("100 g = 0,89 €");
        assertThat(PriceInfo.grundpreisAusGleichung(null)).isEmpty();
        assertThat(PriceInfo.grundpreisAusGleichung("kein Grundpreis")).isEmpty();
    }

    @Test
    void grundpreisProEinheit_netto() {
        assertThat(PriceInfo.grundpreisProEinheit("2.58 / kg")).isEqualTo("1 kg = 2,58 €");
        assertThat(PriceInfo.grundpreisProEinheit("20.18 / kg")).isEqualTo("1 kg = 20,18 €");
        assertThat(PriceInfo.grundpreisProEinheit("1.32 / l")).isEqualTo("1 l = 1,32 €");
        assertThat(PriceInfo.grundpreisProEinheit("0.89 / 100 g")).isEqualTo("100 g = 0,89 €");
        assertThat(PriceInfo.grundpreisProEinheit("")).isEmpty();
    }

    @Test
    void grundpreis_aldi() {
        assertThat(PriceInfo.grundpreis("kg", new BigDecimal("12.3"))).isEqualTo("1 kg = 12,30 €");
        assertThat(PriceInfo.grundpreis("Liter", new BigDecimal("1.32"))).isEqualTo("1 l = 1,32 €");
        assertThat(PriceInfo.grundpreis("kg", null)).isEmpty();
    }
}
