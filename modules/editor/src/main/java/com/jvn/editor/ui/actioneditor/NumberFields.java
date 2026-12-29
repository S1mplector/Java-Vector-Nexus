package com.jvn.editor.ui.actioneditor;

import java.text.DecimalFormatSymbols;

/** Reads numbers typed into text fields. Fields always show a decimal point. */
final class NumberFields {
    private NumberFields() {}

    /**
     * Reads a number. Also accepts a decimal comma where the system uses one. Elsewhere a comma is an error,
     * because "1,000" would otherwise silently become 1.
     *
     * @throws NumberFormatException if the text isn't a number
     */
    static double parse(String text) {
        String trimmed = text.trim();
        if (trimmed.indexOf('.') < 0 && DecimalFormatSymbols.getInstance().getDecimalSeparator() == ',') {
            trimmed = trimmed.replace(',', '.');
        }
        return Double.parseDouble(trimmed);
    }

    /** Returns the number, or the fallback when the text is blank or not a number. Neither can be below zero. */
    static double parseNonNegativeOr(String raw, double fallback) {
        if (raw == null || raw.isBlank()) return Math.max(0.0, fallback);
        try {
            return Math.max(0.0, parse(raw.trim()));
        } catch (NumberFormatException ex) {
            return Math.max(0.0, fallback);
        }
    }
}
