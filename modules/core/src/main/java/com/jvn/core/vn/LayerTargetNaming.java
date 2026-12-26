package com.jvn.core.vn;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * Pure, static naming-convention helpers for resolving Puppeteer/VNS layer
 * and group ids to the runtime entity names {@code VnCharacterSceneAccessor}
 * proxies are registered under (e.g. {@code hero_arm_l},
 * {@code hero_happy_arm_l}). Shared between the fx-module runtime resolver
 * ({@code VnRenderer}) and editor-module diagnostics
 * ({@code PuppeteerVerification}), which have no other common dependency.
 */
public final class LayerTargetNaming {
    private LayerTargetNaming() {
    }

    /**
     * Converts a name to one that can be used as a timeline target. Everything but letters, digits and
     * hyphens becomes a single underscore, and none is left at the start or end. {@code null} gives an empty
     * text.
     */
    public static String selectorSafeName(String raw) {
        String value = raw == null ? "" : raw.trim();
        StringBuilder out = new StringBuilder(value.length());
        boolean separator = false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '-') {
                if (separator && !out.isEmpty()) out.append('_');
                out.append(ch);
                separator = false;
            } else {
                // Collapse runs of underscores/replaced punctuation and omit edge separators
                // in one pass. This is used for every declared expression/layer alias.
                separator = true;
            }
        }
        return out.toString();
    }

    /**
     * Returns the names by which a timeline can address a layer of an expression, the more specific one
     * first.
     *
     * @param expression expression, or blank for {@code neutral}
     * @return the names; empty if a part is missing
     */
    public static List<String> layerTargetNames(String characterId, String expression, String layerId) {
        String safeCharacter = selectorSafeName(characterId);
        String safeExpression = selectorSafeName(expression == null || expression.isBlank() ? "neutral" : expression);
        String safeLayer = selectorSafeName(layerId);
        if (safeCharacter.isBlank() || safeExpression.isBlank() || safeLayer.isBlank()) return List.of();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        names.add(safeCharacter + "_" + safeExpression + "_" + safeLayer);
        names.add(safeCharacter + "_" + safeLayer);
        return List.copyOf(names);
    }

    /**
     * Returns the names by which a timeline can address a layer group, the general one first.
     *
     * @param expression expression, or blank for {@code neutral}
     * @return the names; empty if a part is missing
     */
    public static List<String> groupTargetNames(String characterId, String expression, String groupId) {
        String safeCharacter = selectorSafeName(characterId);
        String safeExpression = selectorSafeName(expression == null || expression.isBlank() ? "neutral" : expression);
        String safeGroup = selectorSafeName(groupId);
        if (safeCharacter.isBlank() || safeExpression.isBlank() || safeGroup.isBlank()) return List.of();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        names.add(safeCharacter + "_" + safeGroup);
        names.add(safeCharacter + "_" + safeExpression + "_" + safeGroup);
        return List.copyOf(names);
    }

    /**
     * Returns the names by which a timeline can address a layer in any of the character's expressions.
     *
     * @param character the character with its expressions; may be {@code null}
     * @param expression expression now shown, or blank for {@code neutral}
     * @return the names; empty if the character id or layer id is missing
     */
    public static List<String> declaredLayerTargetNames(
        VnCharacter character,
        String characterId,
        String expression,
        String layerId
    ) {
        String safeCharacter = selectorSafeName(characterId);
        String safeLayer = selectorSafeName(layerId);
        if (safeCharacter.isBlank() || safeLayer.isBlank()) return List.of();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        names.add(safeCharacter + "_" + safeLayer);
        String currentExpression = selectorSafeName(expression == null || expression.isBlank() ? "neutral" : expression);
        if (!currentExpression.isBlank()) {
            names.add(safeCharacter + "_" + currentExpression + "_" + safeLayer);
        }
        if (character != null) {
            for (String declaredExpression : character.getExpressionLayerIdsByName().keySet()) {
                String safeExpression = selectorSafeName(declaredExpression);
                if (!safeExpression.isBlank()) {
                    names.add(safeCharacter + "_" + safeExpression + "_" + safeLayer);
                }
            }
        }
        return List.copyOf(names);
    }
}
