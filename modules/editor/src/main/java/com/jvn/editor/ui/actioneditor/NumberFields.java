package com.jvn.editor.ui.actioneditor;

import java.text.DecimalFormatSymbols;

/** Reads numbers typed into text fields. Fields always show a decimal point. */
final class NumberFields {
    private NumberFields() {}

    /**
     * Also accepts a decimal comma where the system uses one. Elsewhere a comma is an error,
     * because "1,000" would otherwise silently become 1.
     */
    static double parse(String text) {
        String trimmed = text.trim();
        if (trimmed.indexOf('.') < 0 && DecimalFormatSymbols.getInstance().getDecimalSeparator() == ',') {
            trimmed = trimmed.replace(',', '.');
        }
        return Double.parseDouble(trimmed);
    }
}
