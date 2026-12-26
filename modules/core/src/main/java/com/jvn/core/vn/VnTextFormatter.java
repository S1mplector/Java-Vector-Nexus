package com.jvn.core.vn;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ICU-inspired text formatter for VN dialogue with support for:
 * - Variable interpolation: ${varName}
 * - Plurals: {count, plural, one{# item} other{# items}}
 * - Select (gender/case): {gender, select, male{He} female{She} other{They}}
 * - Number formatting: {amount, number}
 *
 * This extends VnVariableInterpolator with richer formatting capabilities.
 */
public final class VnTextFormatter {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_.-]+)\\}");
    private static final Pattern ICU_BLOCK_START =
        Pattern.compile("\\{([A-Za-z0-9_.-]+),\\s*(plural|select|number)\\s*(?=[,}])");
    private static final Pattern PLURAL_CASE_START = Pattern.compile("(zero|one|two|few|many|other|=\\d+)\\s*\\{");
    private static final Pattern SELECT_CASE_START = Pattern.compile("([A-Za-z0-9_-]+)\\s*\\{");

    private VnTextFormatter() {}

    /**
     * Format a template with variable substitution and ICU-style formatting.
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
     * Get CLDR plural category for English-like languages.
     * This is a simplified implementation covering common cases.
     */
    private static String getPluralCategory(int n) {
        if (n == 0) return "zero";
        if (n == 1) return "one";
        if (n == 2) return "two";
        return "other";
    }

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
