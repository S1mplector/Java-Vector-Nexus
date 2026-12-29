package com.jvn.core.vn;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * The names by which timelines address single layers and layer groups of a character, such as
 * {@code hero_arm_l} or {@code hero_happy_arm_l}.
 *
 * <p>A timeline names what it moves by a text. For layers, this text is made of the character, optionally the
 * expression, and the layer. The game's renderer looks up the entities of {@link VnCharacterSceneAccessor} by
 * these names, and the editor uses the same names to write timelines and to check them. Both must agree, or a
 * timeline moves nothing, so the names are only built here.
 */
public final class LayerTargetNaming {
    private LayerTargetNaming() {
    }

    /**
     * Converts a name to one that can be used in a timeline target. Letters, digits and hyphens stay as they
     * are, including their case. Everything else becomes an underscore; several in a row become one, and none
     * is left at the start or end.
     *
     * @param raw name to convert; {@code null} counts as empty
     * @return the converted name; empty if nothing usable is left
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
     * Returns the names by which a timeline can address a layer of an expression: first the one with the
     * expression, then the one that applies to the layer in every expression.
     *
     * @param characterId character that has the layer
     * @param expression expression, or blank for {@code neutral}
     * @param layerId id of the layer
     * @return the names, unmodifiable; empty if the character, expression or layer has no usable name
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
     * Returns the names by which a timeline can address a layer group: first the one that applies to every
     * expression, then the one with the expression. This is the opposite of the order in
     * {@link #layerTargetNames}.
     *
     * @param characterId character that has the group
     * @param expression expression, or blank for {@code neutral}
     * @param groupId id of the group
     * @return the names, unmodifiable; empty if the character, expression or group has no usable name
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
     * Returns the names by which a timeline can address a layer in any of the character's expressions: the one
     * without an expression, the one with the current expression, and then those with the other declared
     * expressions in no particular order. A timeline written for one expression can thus still find the layer
     * when another one is shown.
     *
     * @param character the character with its expressions; {@code null} leaves out the other expressions
     * @param characterId id of the character
     * @param expression expression now shown, or blank for {@code neutral}
     * @param layerId id of the layer
     * @return the names, unmodifiable; empty if the character id or layer id has no usable name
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
