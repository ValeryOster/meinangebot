package de.angebot.main.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vereinheitlicht Mengen- und Grundpreisangaben der Discounter.
 * <ul>
 *   <li>Menge: "150 g", "1 kg Packung", "0,75 L Flasche"</li>
 *   <li>Grundpreis: "1 kg = 11,93 €", "1 l = 1,32 €", "100 g = 0,89 €"</li>
 * </ul>
 */
public final class PriceInfo {

    /** Penny: "(1 kg = 11.93)" */
    private static final Pattern UNIT_EQUALS_VALUE = Pattern.compile("\\(?\\s*([^=()]+?)\\s*=\\s*(\\d+(?:[.,]\\d+)?)\\s*€?\\s*\\)?");
    /** Netto: "2.58 / kg" oder "0.89 / 100 g" */
    private static final Pattern VALUE_PER_UNIT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*€?\\s*/\\s*(.+)");

    private PriceInfo() {
    }

    /**
     * Normalisiert eine Mengenangabe: "je 150 g" → "150 g", "je 1-kg-Packung" → "1 kg Packung",
     * "0,75-L-Flasche" → "0,75 L Flasche".
     */
    public static String menge(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim().replaceFirst("(?i)^je\\s+", "");
        // Bindestriche zwischen Zahl/Einheit/Gebinde ("1-kg-Packung") durch Leerzeichen ersetzen,
        // aber Bereiche wie "2-3" behalten
        value = value.replaceAll("(?<=[\\p{L}\\d])-(?=\\p{L})|(?<=\\p{L})-(?=\\d)", " ");
        return value.replaceAll("\\s+", " ").trim();
    }

    /** Grundpreis aus Einheit und Wert, z. B. ("kg", 12.3) → "1 kg = 12,30 €", ("Liter", 1.32) → "1 l = 1,32 €". */
    public static String grundpreis(String scale, BigDecimal value) {
        if (value == null || scale == null || scale.isBlank()) {
            return "";
        }
        return einheit(scale) + " = " + euro(value);
    }

    /** Penny: "(1 kg = 11.93)" → "1 kg = 11,93 €". */
    public static String grundpreisAusGleichung(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        Matcher matcher = UNIT_EQUALS_VALUE.matcher(raw.trim());
        if (!matcher.matches()) {
            return "";
        }
        return grundpreis(matcher.group(1), zahl(matcher.group(2)));
    }

    /** Netto: "2.58 / kg" → "1 kg = 2,58 €", "0.89 / 100 g" → "100 g = 0,89 €". */
    public static String grundpreisProEinheit(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        Matcher matcher = VALUE_PER_UNIT.matcher(raw.trim());
        if (!matcher.matches()) {
            return "";
        }
        return grundpreis(matcher.group(2), zahl(matcher.group(1)));
    }

    /** "kg" → "1 kg", "Liter" → "1 l", "100 g" bleibt "100 g". */
    static String einheit(String scale) {
        String unit = scale.trim();
        String lower = unit.toLowerCase(Locale.GERMAN);
        if (lower.equals("liter") || lower.equals("l")) {
            unit = "l";
        } else if (lower.equals("stück") || lower.equals("stk")) {
            unit = "Stück";
        } else if (lower.matches("\\d.*")) {
            return unit.replaceAll("(?i)\\bliter\\b", "l").replaceAll("\\s+", " ");
        }
        return "1 " + unit;
    }

    private static BigDecimal zahl(String value) {
        return new BigDecimal(value.replace(',', '.'));
    }

    private static String euro(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        return format.format(value.setScale(2, RoundingMode.HALF_UP)) + " €";
    }
}
