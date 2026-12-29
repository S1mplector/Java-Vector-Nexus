package com.jvn.core.vn;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills in the variables of a story in a text before it is shown. The syntax follows ICU message formats:
 * <ul>
 * <li><code>${name}</code> is the value of a variable</li>
 * <li><code>{count, plural, one{# item} other{# items}}</code> chooses a text by a number. {@code #} stands for
 * the number, and {@code =3} instead of a name matches exactly this number.</li>
 * <li><code>{gender, select, male{He} female{She} other{They}}</code> chooses a text by a value</li>
 * <li><code>{amount, number}</code> shows a number with at most two decimals</li>
 * </ul>
 *
 * <p>The chosen texts may contain <code>${name}</code>, but no further blocks of the other kinds. Plurals
 * follow English rules only. Use {@link VnVariableInterpolator} where only variables are needed.
 */
public final class VnTextFormatter {
    /** Matches a variable such as <code>${gold}</code>. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_.-]+)\\}");
    /** Matches the start of a block, from its brace to the comma or brace after its type. */
    private static final Pattern ICU_BLOCK_START =
        Pattern.compile("\\{([A-Za-z0-9_.-]+),\\s*(plural|select|number)\\s*(?=[,}])");
    private static final Pattern PLURAL_CASE_START = Pattern.compile("(zero|one|two|few|many|other|=\\d+)\\s*\\{");
    private static final Pattern SELECT_CASE_START = Pattern.compile("([A-Za-z0-9_-]+)\\s*\\{");

    private VnTextFormatter() {}

    /**
     * Returns a text with all blocks and variables filled in. Blocks are handled first, so variables in the
     * chosen text are filled in too. A block without a closing brace is left as it is, and so is everything
     * after it except for variables.
     *
     * @param template text from the script; {@code null} gives an empty text
     * @param variables values by name; {@code null} means none
     * @return the text to show. Variables that are missing give nothing, or 0 in number blocks.
     */
    public static String format(String template, Map<String, ?> variables) {
        if (template == null) return "";
        if (template.isEmpty()) return template;
        if (variables == null) variables = Map.of();

        // First pass: ICU blocks
        String result = processIcuBlocks(template, variables);

        // Second pass: simple variable interpolation
        result = interpolateVariables(result, variables);

        return result;
    }

    /** Replaces the plural, select and number blocks of a text. */
    private static String processIcuBlocks(String template, Map<String, ?> variables) {
        Matcher matcher = ICU_BLOCK_START.matcher(template);
        StringBuilder sb = new StringBuilder();
        int copied = 0;

        while (matcher.find(copied)) {
            int close = closingBrace(template, matcher.start());
            if (close < 0) break;
            Object value = variables.get(matcher.group(1));
            String options = template.substring(matcher.end(), close);

            sb.append(template, copied, matcher.start());
            sb.append(switch (matcher.group(2)) {
                case "plural" -> formatPlural(value, options);
                case "select" -> formatSelect(value, options);
                default -> formatNumber(value);
            });
            copied = close + 1;
        }
        return sb.append(template, copied, template.length()).toString();
    }

    /** The brace that closes the one at {@code open}, or -1 if there is none. */
    private static int closingBrace(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return i;
        }
        return -1;
    }

    /** Splits {@code one{a} other{b}} into its names and texts. A text may hold placeholders with braces. */
    private static Map<String, String> readCases(String options, Pattern caseStart) {
        Map<String, String> cases = new LinkedHashMap<>();
        Matcher matcher = caseStart.matcher(options);
        int from = 0;
        while (matcher.find(from)) {
            int open = matcher.end() - 1;
            int close = closingBrace(options, open);
            if (close < 0) break;
            cases.put(matcher.group(1), options.substring(open + 1, close));
            from = close + 1;
        }
        return cases;
    }

    /**
     * Chooses the text for a number. An exact match such as {@code =3} comes first, then the category, then
     * {@code other}.
     *
     * @param value the number; anything that isn't one counts as 0
     * @param options the cases, such as {@code one{# item} other{# items}}
     * @return the chosen text with the number in place of {@code #}; empty if no case fits
     */
    private static String formatPlural(Object value, String options) {
        if (options == null || options.isBlank()) return "";

        int count = toInt(value);
        String category = getPluralCategory(count);

        // First try exact match (=N)
        String exactMatch = null;
        String categoryMatch = null;
        String otherMatch = "";

        for (var entry : readCases(options, PLURAL_CASE_START).entrySet()) {
            String caseKey = entry.getKey();
            String caseValue = entry.getValue();

            if (caseKey.startsWith("=")) {
                int exactNum = Integer.parseInt(caseKey.substring(1));
                if (exactNum == count) {
                    exactMatch = caseValue;
                }
            } else if (caseKey.equals(category)) {
                categoryMatch = caseValue;
            } else if (caseKey.equals("other")) {
                otherMatch = caseValue;
            }
        }

        String result = exactMatch != null ? exactMatch : (categoryMatch != null ? categoryMatch : otherMatch);
        // Replace # with the actual count
        return result.replace("#", String.valueOf(count));
    }

    /**
     * Chooses the text for a value. Case doesn't matter.
     *
     * @param value the value; {@code null} counts as {@code other}
     * @param options the cases, such as {@code male{He} other{They}}
     * @return the chosen text, that of {@code other} if none fits, or an empty text if that is missing too
     */
    private static String formatSelect(Object value, String options) {
        if (options == null || options.isBlank()) return "";

        String key = value != null ? value.toString().toLowerCase(Locale.ROOT) : "other";
        String match = null;
        String otherMatch = "";

        for (var entry : readCases(options, SELECT_CASE_START).entrySet()) {
            String caseKey = entry.getKey().toLowerCase(Locale.ROOT);
            String caseValue = entry.getValue();

            if (caseKey.equals(key)) {
                match = caseValue;
            } else if (caseKey.equals("other")) {
                otherMatch = caseValue;
            }
        }

        return match != null ? match : otherMatch;
    }

    /**
     * Returns a number as text. Whole numbers have no decimals; others have two, with the decimal separator of
     * the computer's language. A value that isn't a number is returned as text, and {@code null} as 0.
     */
    private static String formatNumber(Object value) {
        if (value == null) return "0";
        if (value instanceof Number num) {
            if (value instanceof Double || value instanceof Float) {
                double d = num.doubleValue();
                if (d == Math.floor(d) && !Double.isInfinite(d)) {
                    return String.valueOf((long) d);
                }
                return String.format("%.2f", d);
            }
            return String.valueOf(num);
        }
        return value.toString();
    }

    private static String interpolateVariables(String template, Map<String, ?> variables) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String key = matcher.group(1);
            Object value = variables.get(key);
            String replacement = value == null ? "" : String.valueOf(value);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Returns the name of the plural case for a number: {@code zero}, {@code one}, {@code two} or
     * {@code other}. If a text has no {@code zero} or {@code two}, {@code other} is used, which is right for
     * English.
     */
    private static String getPluralCategory(int n) {
        if (n == 0) return "zero";
        if (n == 1) return "one";
        if (n == 2) return "two";
        return "other";
    }

    /** Converts a value to a whole number. Decimals are cut off, and anything that isn't a number counts as 0. */
    private static int toInt(Object value) {
        if (value == null) return 0;
        if (value instanceof Number num) return num.intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
