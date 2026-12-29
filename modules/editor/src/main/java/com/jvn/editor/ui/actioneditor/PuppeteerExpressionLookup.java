package com.jvn.editor.ui.actioneditor;

import com.jvn.core.text.TextValues;
import com.jvn.editor.ui.LayeredCharacterProjectCatalog;
import com.jvn.editor.ui.PuppeteerLauncherPanel;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Finds characters, their expressions and the images that show them. They come from the story position
 * Puppeteer was opened at and from the project's scripts; the story position wins.
 */
final class PuppeteerExpressionLookup {
    private PuppeteerLauncherPanel.@Nullable SceneSnapshot snapshot;
    // Keys are "character/expression".
    private final Map<String, String> snapshotImages = new LinkedHashMap<>();
    private final Map<String, List<PuppeteerLauncherPanel.CharacterLayerEntry>> snapshotLayers = new LinkedHashMap<>();
    private final Map<String, List<ExpressionLayerSpec>> projectLayers = new LinkedHashMap<>();

    /**
     * Sets the story position that Puppeteer was opened at and forgets the images of the one before.
     * {@code null} means that it wasn't opened from a story position.
     */
    void setSnapshot(PuppeteerLauncherPanel.@Nullable SceneSnapshot snapshot) {
        this.snapshot = snapshot;
        snapshotImages.clear();
        snapshotLayers.clear();
        if (snapshot == null) return;
        if (snapshot.characterImagePaths != null) snapshotImages.putAll(snapshot.characterImagePaths);
        if (snapshot.characterPresetLayers != null) snapshotLayers.putAll(snapshot.characterPresetLayers);
    }

    /** Whether Puppeteer was opened from a place in a story rather than on a JES scene. */
    boolean isStory() {
        return snapshot != null && (snapshot.backgroundId != null || !snapshot.characters.isEmpty());
    }

    /**
     * Replaces the project's expressions with those declared in its scripts. Expressions without a layer image
     * are left out, and {@code null} removes all of them.
     */
    void loadProject(@Nullable File projectRoot) {
        projectLayers.clear();
        Map<String, Map<String, List<LayeredCharacterProjectCatalog.ExpressionLayer>>> catalog =
            LayeredCharacterProjectCatalog.loadExpressionPresets(projectRoot);
        for (Map.Entry<String, Map<String, List<LayeredCharacterProjectCatalog.ExpressionLayer>>> character
            : catalog.entrySet()) {
            String characterId = character.getKey();
            if (characterId == null || characterId.isBlank() || character.getValue() == null) continue;
            for (Map.Entry<String, List<LayeredCharacterProjectCatalog.ExpressionLayer>> expression
                : character.getValue().entrySet()) {
                if (expression.getKey() == null || expression.getKey().isBlank()) continue;
                List<ExpressionLayerSpec> layers = expression.getValue() == null
                    ? List.of()
                    : expression.getValue().stream()
                        .filter(layer -> layer != null && layer.path() != null && !layer.path().isBlank())
                        .map(layer -> new ExpressionLayerSpec(layer.layerId(), layer.path()))
                        .toList();
                if (!layers.isEmpty()) {
                    projectLayers.put(
                        characterId.trim() + "/" + expression.getKey().trim(),
                        layers);
                }
            }
        }
    }

    /**
     * Returns the character that an entity or group belongs to. Names start with the character's ID in the form
     * used for entities, so {@code hero_happy_face} belongs to {@code hero}. The story position is searched
     * first, then the project.
     *
     * @param rawSelection name of the entity, group or character
     * @return the character's ID, the name itself if no character matches, or an empty string for a blank name
     */
    String characterId(@Nullable String rawSelection) {
        String selection = rawSelection == null ? "" : rawSelection.trim();
        if (selection.isBlank()) return "";
        if (snapshot != null) {
            for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
                if (character == null || character.characterId == null || character.characterId.isBlank()) continue;
                String characterId = character.characterId.trim();
                String safeCharacter = PuppeteerLauncherPanel.selectorSafeName(characterId);
                String groupName = PuppeteerLauncherPanel.snapshotCharacterGroupName(character);
                if (selection.equals(characterId)
                    || selection.equals(groupName)
                    || selection.startsWith(groupName + "_")
                    || (!safeCharacter.isBlank() && selection.startsWith(safeCharacter + "_"))) {
                    return characterId;
                }
            }
        }
        for (String key : projectLayers.keySet()) {
            int slash = key == null ? -1 : key.indexOf('/');
            if (slash <= 0) continue;
            String characterId = key.substring(0, slash);
            String safeCharacter = PuppeteerLauncherPanel.selectorSafeName(characterId);
            if (selection.equals(characterId)
                || (!safeCharacter.isBlank() && selection.startsWith(safeCharacter + "_"))) {
                return characterId;
            }
        }
        return selection;
    }

    /**
     * Returns whether a sprite is a layer of this character, and not of another one whose longer id starts the same
     * way, such as {@code hero_twin} for {@code hero}.
     */
    boolean belongsTo(String entityName, String characterId) {
        String prefix = PuppeteerLauncherPanel.selectorSafeName(characterId) + "_";
        if (!entityName.startsWith(prefix)) return false;
        if (snapshot == null) return true;
        return snapshot.characters.stream()
            .filter(character -> character != null && character.characterId != null)
            .map(character -> PuppeteerLauncherPanel.selectorSafeName(character.characterId.trim()) + "_")
            .noneMatch(other -> other.length() > prefix.length() && other.startsWith(prefix) && entityName.startsWith(other));
    }

    /** Returns the character that a selected entity belongs to, or the first one in the scene when nothing is selected. */
    String characterIdOrFirst(@Nullable String selected) {
        String inferred = characterId(selected);
        if (inferred != null && !inferred.isBlank()) return inferred;
        if (snapshot != null && !snapshot.characters.isEmpty()) {
            PuppeteerLauncherPanel.CharacterEntry first = snapshot.characters.get(0);
            if (first != null && first.characterId != null && !first.characterId.isBlank()) {
                return first.characterId;
            }
        }
        return "";
    }

    /** Returns every character that could change expression, the selected one first. */
    List<String> characterIds(@Nullable String selected, AnimationProject project) {
        LinkedHashSet<String> targets = new LinkedHashSet<>();
        String inferred = characterIdOrFirst(selected);
        if (inferred != null && !inferred.isBlank()) targets.add(inferred);
        if (snapshot != null) {
            for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
                if (character != null && character.characterId != null && !character.characterId.isBlank()) {
                    targets.add(character.characterId.trim());
                }
            }
        }
        for (String key : snapshotImages.keySet()) {
            int slash = key == null ? -1 : key.indexOf('/');
            if (slash > 0) targets.add(key.substring(0, slash));
        }
        for (String key : snapshotLayers.keySet()) {
            int slash = key == null ? -1 : key.indexOf('/');
            if (slash > 0) targets.add(key.substring(0, slash));
        }
        for (String key : projectLayers.keySet()) {
            int slash = key == null ? -1 : key.indexOf('/');
            if (slash > 0) targets.add(key.substring(0, slash));
        }
        for (EntityTrack track : project.getTracks()) {
            if (track != null && track.getEntityName() != null && !track.getEntityName().isBlank()) {
                targets.add(characterId(track.getEntityName()));
            }
        }
        return List.copyOf(targets);
    }

    /** Returns the known expressions of a character, or only "neutral" when there are none. */
    List<String> expressionsOf(@Nullable String rawTarget) {
        String target = characterId(rawTarget);
        LinkedHashSet<String> expressions = new LinkedHashSet<>();
        if (snapshot != null) {
            for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
                if (character == null || !Objects.equals(character.characterId, target)) continue;
                if (character.expression != null && !character.expression.isBlank()) {
                    expressions.add(character.expression.trim());
                }
            }
        }
        String prefix = target == null || target.isBlank() ? "" : target + "/";
        for (String key : snapshotImages.keySet()) {
            if (key != null && key.startsWith(prefix) && key.length() > prefix.length()) {
                expressions.add(key.substring(prefix.length()));
            }
        }
        for (String key : snapshotLayers.keySet()) {
            if (key != null && key.startsWith(prefix) && key.length() > prefix.length()) {
                expressions.add(key.substring(prefix.length()));
            }
        }
        for (String key : projectLayers.keySet()) {
            if (key != null && key.startsWith(prefix) && key.length() > prefix.length()) {
                expressions.add(key.substring(prefix.length()));
            }
        }
        if (expressions.isEmpty()) expressions.add("neutral");
        return List.copyOf(expressions);
    }

    /** Returns the expression a character has in the scene, or else its first known one. */
    String preferredExpression(@Nullable String rawTarget) {
        String target = characterId(rawTarget);
        if (snapshot != null) {
            for (PuppeteerLauncherPanel.CharacterEntry character : snapshot.characters) {
                if (character == null || !Objects.equals(character.characterId, target)) continue;
                if (character.expression != null && !character.expression.isBlank()) return character.expression.trim();
            }
        }
        List<String> suggestions = expressionsOf(target);
        return suggestions.isEmpty() ? "neutral" : suggestions.get(0);
    }

    /** Returns an expression's image, or an empty string when there is none. */
    String imagePath(@Nullable String rawTarget, @Nullable String expressionOrId) {
        String target = characterId(rawTarget);
        String token = expressionOrId == null ? "" : expressionOrId.trim();
        if (target.isBlank() || token.isBlank()) return "";
        String mapped = snapshotImages.get(target + "/" + token);
        return mapped == null ? "" : mapped.trim();
    }

    /**
     * Returns the layers of an expression. They come from the first of these that has any: the {@code layers}
     * of the cue, the story position, the project, and the images in the cue's or expression's {@code path},
     * separated by {@code |}.
     *
     * @param rawTarget the character, or an entity that belongs to it
     * @param expression the expression
     * @param payload values of the cue; may be empty
     * @return the layers, or an empty list for a single image
     */
    List<ExpressionLayerSpec> layers(String rawTarget,
                                     String expression,
                                     Map<String, String> payload) {
        List<ExpressionLayerSpec> fromPayload = parseLayers(payload.get("layers"));
        if (!fromPayload.isEmpty()) return fromPayload;

        String target = characterId(rawTarget);
        String token = expression == null ? "" : expression.trim();
        if (!target.isBlank() && !token.isBlank()) {
            List<PuppeteerLauncherPanel.CharacterLayerEntry> mapped = snapshotLayers.get(target + "/" + token);
            if (mapped != null && !mapped.isEmpty()) {
                List<ExpressionLayerSpec> specs = new ArrayList<>();
                for (PuppeteerLauncherPanel.CharacterLayerEntry layer : mapped) {
                    if (layer == null || layer.path == null || layer.path.isBlank()) continue;
                    specs.add(new ExpressionLayerSpec(layer.layerId, layer.path));
                }
                if (!specs.isEmpty()) return specs;
            }
            List<ExpressionLayerSpec> projectMapped = projectLayers.get(target + "/" + token);
            if (projectMapped != null && !projectMapped.isEmpty()) {
                return List.copyOf(projectMapped);
            }
        }

        String path = TextValues.firstNonBlankOrEmpty(payload.get("path"), imagePath(target, token));
        if (path.isBlank() || path.indexOf('|') < 0) return List.of();
        List<ExpressionLayerSpec> specs = new ArrayList<>();
        int index = 1;
        for (String part : path.split("\\|")) {
            String layerPath = part == null ? "" : part.trim();
            if (layerPath.isBlank()) continue;
            specs.add(new ExpressionLayerSpec("layer" + index++, layerPath));
        }
        return List.copyOf(specs);
    }

    /**
     * Adds the path and layers of an expression to a cue that shows one, unless the cue already has them. Cues
     * of other types than {@code expression}, {@code show} and {@code replace} stay unchanged.
     *
     * @param type type of the cue
     * @param payload values of the cue, which this changes
     * @param rawTarget the character, or an entity that belongs to it
     * @param expression the expression that is shown
     * @param directPath image to use instead of the expression's own, or blank
     */
    void addDetails(String type,
                    Map<String, String> payload,
                    String rawTarget,
                    String expression,
                    String directPath) {
        if (payload == null) return;
        String normalizedType = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("expression", "show", "replace").contains(normalizedType)) return;
        String target = characterId(rawTarget);
        if (target.isBlank() || expression == null || expression.isBlank()) return;
        String path = directPath == null || directPath.isBlank()
            ? imagePath(target, expression)
            : directPath.trim();
        if (!path.isBlank()) {
            payload.putIfAbsent("path", path);
        }
        if (!payload.containsKey("layers")) {
            Map<String, String> pathPayload = path.isBlank() ? Map.of() : Map.of("path", path);
            String layerPayload = encodeLayers(layers(target, expression, pathPayload));
            if (!layerPayload.isBlank()) {
                payload.put("layers", layerPayload);
            }
        }
    }

    /**
     * Reads layers written by {@link #encodeLayers}. A part without an equals sign is a path, and its layer is
     * named by its position. Blank text gives an empty list.
     */
    static List<ExpressionLayerSpec> parseLayers(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<ExpressionLayerSpec> specs = new ArrayList<>();
        int index = 1;
        for (String token : raw.split("\\|")) {
            String part = token == null ? "" : token.trim();
            if (part.isBlank()) continue;
            int sep = part.indexOf('=');
            String layerId = sep > 0 ? part.substring(0, sep).trim() : "layer" + index;
            String path = sep > 0 && sep < part.length() - 1 ? part.substring(sep + 1).trim() : part;
            if (!path.isBlank()) specs.add(new ExpressionLayerSpec(layerId, path));
            index++;
        }
        return List.copyOf(specs);
    }

    /**
     * Writes layers as {@code id=path | id=path}, the form of a cue's {@code layers}. Layers without a path are
     * left out, and those without an ID are numbered.
     */
    static String encodeLayers(List<ExpressionLayerSpec> layers) {
        if (layers == null || layers.isEmpty()) return "";
        StringBuilder encoded = new StringBuilder();
        int index = 1;
        for (ExpressionLayerSpec layer : layers) {
            if (layer == null || layer.path() == null || layer.path().isBlank()) continue;
            if (!encoded.isEmpty()) encoded.append(" | ");
            String layerId = layer.layerId() == null || layer.layerId().isBlank()
                ? "layer" + index
                : layer.layerId().trim();
            encoded.append(layerId).append('=').append(layer.path().trim());
            index++;
        }
        return encoded.toString();
    }

    /**
     * Returns the images of the layers as one composite path, separated by {@code |}. Layers without a path are
     * left out.
     */
    static String pathSpec(List<ExpressionLayerSpec> layers) {
        if (layers == null || layers.isEmpty()) return "";
        StringBuilder pathSpec = new StringBuilder();
        for (ExpressionLayerSpec layer : layers) {
            if (layer == null || layer.path() == null || layer.path().isBlank()) continue;
            if (!pathSpec.isEmpty()) pathSpec.append(" | ");
            pathSpec.append(layer.path().trim());
        }
        return pathSpec.toString();
    }
}
