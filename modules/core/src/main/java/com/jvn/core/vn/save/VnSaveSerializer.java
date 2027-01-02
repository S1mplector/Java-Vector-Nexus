package com.jvn.core.vn.save;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JSON-based serializer for VN save data.
 * Replaces Java object serialization with a human-readable, versionable format.
 */
public final class VnSaveSerializer {
    private static final String KEY_SCHEMA_VERSION = "schemaVersion";
    private static final String KEY_SCENARIO_ID = "scenarioId";
    private static final String KEY_NODE_INDEX = "nodeIndex";
    private static final String KEY_SCRIPT_OUTLINE = "scriptOutline";
    private static final String KEY_BACKGROUND_ID = "backgroundId";
    private static final String KEY_VARIABLES = "variables";
    private static final String KEY_READ_NODES = "readNodes";
    private static final String KEY_VISIBLE_CHARACTERS = "visibleCharacters";
    private static final String KEY_SKIP_MODE = "skipMode";
    private static final String KEY_AUTO_PLAY_MODE = "autoPlayMode";
    private static final String KEY_AUTO_PLAY_TIMER = "autoPlayTimer";
    private static final String KEY_UI_HIDDEN = "uiHidden";
    private static final String KEY_SETTINGS = "settings";
    private static final String KEY_SAVE_TIMESTAMP = "saveTimestamp";
    private static final String KEY_SAVE_NAME = "saveName";
    private static final String KEY_DETACHED_CHARACTERS = "detachedCharacters";
    private static final String KEY_TIMELINE_POSES = "timelinePoses";
    private static final String KEY_DYNAMIC_GROUPS = "dynamicGroups";
    private static final String KEY_OVERLAY_SCREENS = "overlayScreens";
    private static final String KEY_PARTICLES = "particles";
    private static final String KEY_CALL_STACK = "callStack";
    private static final String KEY_GLOBAL_POSITION_CHARACTERS = "globalPositionCharacters";
    private static final String KEY_CHARACTER_DEFINED_POSITIONS = "characterDefinedPositions";
    private static final String KEY_SCRIPT_NAME = "scriptName";
    private static final String KEY_MUSIC_TRACK = "musicTrack";
    private static final String KEY_MUSIC_LOOP = "musicLoop";
    private static final String KEY_MUSIC_VOLUME = "musicVolume";
    private static final String KEY_RPG_STATE_SERIALIZED = "rpgStateSerialized";

    private VnSaveSerializer() {}

    /**
     * Serialize save data to JSON string.
     *
     * @throws IOException if the game's own data can't be saved, instead of leaving it out
     */
    public static String toJson(VnSaveData data) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        
        // Schema version
        appendField(sb, KEY_SCHEMA_VERSION, data.getSchemaVersion(), false);
        
        // Core state
        appendStringField(sb, KEY_SCENARIO_ID, data.getScenarioId());
        appendStringField(sb, KEY_SCRIPT_NAME, data.getScriptName());
        appendField(sb, KEY_NODE_INDEX, data.getCurrentNodeIndex(), false);
        appendStringField(sb, KEY_SCRIPT_OUTLINE, data.getScriptOutline());
        appendStringField(sb, KEY_BACKGROUND_ID, data.getCurrentBackgroundId());
        appendStringField(sb, KEY_MUSIC_TRACK, data.getMusicTrack());
        appendField(sb, KEY_MUSIC_LOOP, data.isMusicLoop(), false);
        appendField(sb, KEY_MUSIC_VOLUME, data.getMusicVolume(), false);
        
        // Variables (as JSON object)
        sb.append("  \"").append(KEY_VARIABLES).append("\": ");
        appendVariablesObject(sb, data.getVariables());
        sb.append(",\n");
        
        // Read nodes (as JSON array)
        sb.append("  \"").append(KEY_READ_NODES).append("\": ");
        appendIntArray(sb, data.getReadNodes());
        sb.append(",\n");
        
        // Visible characters
        sb.append("  \"").append(KEY_VISIBLE_CHARACTERS).append("\": ");
        appendCharactersObject(sb, data.getVisibleCharacters());
        sb.append(",\n");
        sb.append("  \"").append(KEY_DETACHED_CHARACTERS).append("\": ");
        appendCharactersObject(sb, data.getDetachedCharacters());
        sb.append(",\n");
        sb.append("  \"").append(KEY_TIMELINE_POSES).append("\": ");
        appendCharactersObject(sb, data.getTimelinePoses());
        sb.append(",\n");

        sb.append("  \"").append(KEY_PARTICLES).append("\": ");
        appendStringObject(sb, data.getParticles());
        sb.append(",\n");

        sb.append("  \"").append(KEY_DYNAMIC_GROUPS).append("\": ");
        appendStringObject(sb, data.getDynamicGroups());
        sb.append(",\n");
        sb.append("  \"").append(KEY_OVERLAY_SCREENS).append("\": [");
        for (int i = 0; i < data.getOverlayScreens().size(); i++) {
            VnSaveData.OverlayRef screen = data.getOverlayScreens().get(i);
            if (i > 0) sb.append(", ");
            sb.append("{\"id\": ");
            appendValue(sb, screen.id());
            sb.append(", \"node\": ").append(screen.node());
            sb.append(", \"remainingMs\": ").append(screen.remainingMs()).append("}");
        }
        sb.append("],\n");

        // CALL/RETURN stack and character global-position metadata
        sb.append("  \"").append(KEY_CALL_STACK).append("\": ");
        appendIntegerList(sb, data.getCallStack());
        sb.append(",\n");
        sb.append("  \"").append(KEY_GLOBAL_POSITION_CHARACTERS).append("\": ");
        appendStringArray(sb, data.getGlobalPositionCharacters());
        sb.append(",\n");
        sb.append("  \"").append(KEY_CHARACTER_DEFINED_POSITIONS).append("\": ");
        appendStringObject(sb, data.getCharacterDefinedPositions());
        sb.append(",\n");
        
        // Modes
        appendField(sb, KEY_SKIP_MODE, data.isSkipMode(), false);
        appendField(sb, KEY_AUTO_PLAY_MODE, data.isAutoPlayMode(), false);
        appendField(sb, KEY_AUTO_PLAY_TIMER, data.getAutoPlayTimer(), false);
        appendField(sb, KEY_UI_HIDDEN, data.isUiHidden(), false);
        
        // Settings
        sb.append("  \"").append(KEY_SETTINGS).append("\": ");
        appendSettingsObject(sb, data.getSettings());
        sb.append(",\n");
        
        // Metadata
        appendField(sb, KEY_SAVE_TIMESTAMP, data.getSaveTimestamp(), false);
        appendStringField(sb, KEY_SAVE_NAME, data.getSaveName());
        appendStringField(sb, KEY_RPG_STATE_SERIALIZED, serializeToBase64(data.getRpgState()), true);
        
        sb.append("}");
        return sb.toString();
    }

    private static String toNullableString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * Deserialize save data from JSON string.
     */
    public static VnSaveData fromJson(String json) throws IOException {
        return decode(parseJsonObject(json));
    }

    /** Slot files must contain a position. A valid but unrelated JSON object is never a known good save. */
    static VnSaveData readSlot(String json) throws IOException {
        Map<String, Object> map = parseJsonObject(json);
        try {
            VnSaveData data = decode(map);
            if (!(map.get(KEY_NODE_INDEX) instanceof Number node) || node.doubleValue() != node.intValue()
                    || node.intValue() < 0) throw new IOException("Missing or invalid story position");
            return data;
        } catch (RuntimeException incompatible) {
            throw new IOException("Unsupported save format", incompatible);
        }
    }

    private static VnSaveData decode(Map<String, Object> map) throws IOException {
        VnSaveData data = new VnSaveData();
        
        if (map.containsKey(KEY_SCHEMA_VERSION)) {
            if (!(map.get(KEY_SCHEMA_VERSION) instanceof Number version)
                    || version.doubleValue() != version.intValue()) {
                throw new IOException("Unsupported save schema version");
            }
            data.setSchemaVersion(version.intValue());
            // A newer schema may change field types or require game classes we cannot load.
            VnSaveManager.checkVersion(data);
        }
        if (map.containsKey(KEY_SCENARIO_ID)) {
            data.setScenarioId((String) map.get(KEY_SCENARIO_ID));
        }
        if (map.containsKey(KEY_SCRIPT_NAME)) {
            data.setScriptName((String) map.get(KEY_SCRIPT_NAME));
        }
        if (map.containsKey(KEY_NODE_INDEX)) {
            data.setCurrentNodeIndex(((Number) map.get(KEY_NODE_INDEX)).intValue());
        }
        if (map.get(KEY_SCRIPT_OUTLINE) instanceof String outline) {
            data.setScriptOutline(outline);
        }
        if (map.containsKey(KEY_BACKGROUND_ID)) {
            data.setCurrentBackgroundId((String) map.get(KEY_BACKGROUND_ID));
        }
        data.setMusicTrack((String) map.get(KEY_MUSIC_TRACK));
        data.setMusicLoop(Boolean.TRUE.equals(map.get(KEY_MUSIC_LOOP)));
        if (map.get(KEY_MUSIC_VOLUME) instanceof Number volume) {
            data.setMusicVolume(volume.doubleValue());
        }
        if (map.containsKey(KEY_VARIABLES)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> vars = (Map<String, Object>) map.get(KEY_VARIABLES);
            data.setVariables(vars != null ? new HashMap<>(vars) : new HashMap<>());
        }
        if (map.containsKey(KEY_READ_NODES)) {
            @SuppressWarnings("unchecked")
            List<Number> readList = (List<Number>) map.get(KEY_READ_NODES);
            Set<Integer> readNodes = new HashSet<>();
            if (readList != null) {
                for (Number n : readList) {
                    readNodes.add(n.intValue());
                }
            }
            data.setReadNodes(readNodes);
        }
        if (map.containsKey(KEY_VISIBLE_CHARACTERS)) {
            data.setVisibleCharacters(readCharactersObject(map.get(KEY_VISIBLE_CHARACTERS)));
        }
        if (map.containsKey(KEY_DETACHED_CHARACTERS)) {
            data.setDetachedCharacters(readCharactersObject(map.get(KEY_DETACHED_CHARACTERS)));
        }
        if (map.containsKey(KEY_TIMELINE_POSES)) {
            data.setTimelinePoses(readCharactersObject(map.get(KEY_TIMELINE_POSES)));
        }
        if (map.get(KEY_PARTICLES) instanceof Map<?, ?> saved) {
            Map<String, String> particles = new HashMap<>();
            saved.forEach((key, value) -> particles.put(String.valueOf(key), toNullableString(value)));
            data.setParticles(particles);
        }
        if (map.get(KEY_DYNAMIC_GROUPS) instanceof Map<?, ?> groups) {
            groups.forEach((key, value) -> {
                if (key instanceof String target && !target.isBlank() && value instanceof String parent
                        && !parent.isBlank() && !target.equals(parent)) {
                    data.getDynamicGroups().put(target, parent);
                }
            });
        }
        if (map.get(KEY_OVERLAY_SCREENS) instanceof List<?> screens) {
            for (Object value : screens) {
                if (value instanceof Map<?, ?> screen && screen.get("id") instanceof String id && !id.isBlank()
                        && screen.get("node") instanceof Integer node && node >= 0
                        && screen.get("remainingMs") instanceof Number ms && !(ms instanceof Double) && ms.longValue() >= 0L) {
                    data.getOverlayScreens().add(new VnSaveData.OverlayRef(id, node, ms.longValue()));
                }
            }
        }
        if (map.containsKey(KEY_CALL_STACK)) {
            @SuppressWarnings("unchecked")
            List<Object> callList = (List<Object>) map.get(KEY_CALL_STACK);
            List<Integer> callStack = new ArrayList<>();
            if (callList != null) {
                for (Object value : callList) {
                    if (value instanceof Number number) {
                        callStack.add(number.intValue());
                    } else if (value != null) {
                        try {
                            callStack.add(Integer.parseInt(String.valueOf(value)));
                        } catch (NumberFormatException ignored) {
// reason: malformed numeric text input; caller uses fallback value
                        }
                    }
                }
            }
            data.setCallStack(callStack);
        }
        if (map.containsKey(KEY_GLOBAL_POSITION_CHARACTERS)) {
            @SuppressWarnings("unchecked")
            List<Object> globalCharsRaw = (List<Object>) map.get(KEY_GLOBAL_POSITION_CHARACTERS);
            Set<String> globalChars = new HashSet<>();
            if (globalCharsRaw != null) {
                for (Object value : globalCharsRaw) {
                    String id = toNullableString(value);
                    if (id != null && !id.isBlank()) globalChars.add(id);
                }
            }
            data.setGlobalPositionCharacters(globalChars);
        }
        if (map.containsKey(KEY_CHARACTER_DEFINED_POSITIONS)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> raw = (Map<String, Object>) map.get(KEY_CHARACTER_DEFINED_POSITIONS);
            Map<String, String> defined = new HashMap<>();
            if (raw != null) {
                for (Map.Entry<String, Object> entry : raw.entrySet()) {
                    if (entry.getKey() == null || entry.getKey().isBlank()) continue;
                    String value = toNullableString(entry.getValue());
                    if (value != null && !value.isBlank()) {
                        defined.put(entry.getKey(), value);
                    }
                }
            }
            data.setCharacterDefinedPositions(defined);
        }
        if (map.containsKey(KEY_SKIP_MODE)) {
            data.setSkipMode(Boolean.TRUE.equals(map.get(KEY_SKIP_MODE)));
        }
        if (map.containsKey(KEY_AUTO_PLAY_MODE)) {
            data.setAutoPlayMode(Boolean.TRUE.equals(map.get(KEY_AUTO_PLAY_MODE)));
        }
        if (map.containsKey(KEY_AUTO_PLAY_TIMER)) {
            data.setAutoPlayTimer(((Number) map.get(KEY_AUTO_PLAY_TIMER)).longValue());
        }
        if (map.containsKey(KEY_UI_HIDDEN)) {
            data.setUiHidden(Boolean.TRUE.equals(map.get(KEY_UI_HIDDEN)));
        }
        if (map.containsKey(KEY_SETTINGS)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> settingsMap = (Map<String, Object>) map.get(KEY_SETTINGS);
            data.setSettings(parseSettings(settingsMap));
        }
        if (map.containsKey(KEY_SAVE_TIMESTAMP)) {
            data.setSaveTimestamp(((Number) map.get(KEY_SAVE_TIMESTAMP)).longValue());
        }
        if (map.containsKey(KEY_SAVE_NAME)) {
            data.setSaveName((String) map.get(KEY_SAVE_NAME));
        }
        if (map.containsKey(KEY_RPG_STATE_SERIALIZED)) {
            data.setRpgState(deserializeFromBase64((String) map.get(KEY_RPG_STATE_SERIALIZED)));
        }
        
        return data;
    }

    /**
     * Write save data to file as JSON.
     */
    public static void writeToFile(VnSaveData data, Path path) throws IOException {
        String json = toJson(data);
        Files.createDirectories(path.getParent());
        Files.writeString(path, json, StandardCharsets.UTF_8);
    }

    /**
     * Read save data from JSON file.
     */
    public static VnSaveData readFromFile(Path path) throws IOException {
        String json = Files.readString(path, StandardCharsets.UTF_8);
        return readSlot(json);
    }

    // --- Helper methods for JSON generation ---

    private static void appendField(StringBuilder sb, String key, Object value, boolean last) {
        sb.append("  \"").append(key).append("\": ").append(value);
        if (!last) sb.append(",");
        sb.append("\n");
    }

    private static void appendStringField(StringBuilder sb, String key, String value) {
        appendStringField(sb, key, value, false);
    }

    private static void appendStringField(StringBuilder sb, String key, String value, boolean last) {
        sb.append("  \"").append(key).append("\": ");
        if (value == null) {
            sb.append("null");
        } else {
            sb.append("\"").append(escapeJson(value)).append("\"");
        }
        if (!last) sb.append(",");
        sb.append("\n");
    }

    private static void appendVariablesObject(StringBuilder sb, Map<String, Object> variables) {
        sb.append("{");
        if (variables != null && !variables.isEmpty()) {
            sb.append("\n");
            int i = 0;
            for (Map.Entry<String, Object> entry : variables.entrySet()) {
                sb.append("    \"").append(escapeJson(entry.getKey())).append("\": ");
                appendValue(sb, entry.getValue());
                if (i < variables.size() - 1) sb.append(",");
                sb.append("\n");
                i++;
            }
            sb.append("  ");
        }
        sb.append("}");
    }

    private static void appendValue(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof String) {
            sb.append("\"").append(escapeJson((String) value)).append("\"");
        } else if (value instanceof Number number && (number instanceof Double || number instanceof Float)
                && !Double.isFinite(number.doubleValue())) {
            // JSON has no infinity or NaN. An exponent that is too large is valid and is read back as infinity.
            sb.append(Double.isNaN(number.doubleValue()) ? "\"NaN\"" : number.doubleValue() > 0 ? "1e999" : "-1e999");
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else {
            sb.append("\"").append(escapeJson(value.toString())).append("\"");
        }
    }

    private static void appendIntArray(StringBuilder sb, Set<Integer> set) {
        sb.append("[");
        if (set != null && !set.isEmpty()) {
            int i = 0;
            for (Integer val : set) {
                sb.append(val);
                if (i < set.size() - 1) sb.append(", ");
                i++;
            }
        }
        sb.append("]");
    }

    private static void appendIntegerList(StringBuilder sb, List<Integer> values) {
        sb.append("[");
        if (values != null && !values.isEmpty()) {
            for (int i = 0; i < values.size(); i++) {
                sb.append(values.get(i));
                if (i < values.size() - 1) sb.append(", ");
            }
        }
        sb.append("]");
    }

    private static void appendStringArray(StringBuilder sb, Set<String> values) {
        sb.append("[");
        if (values != null && !values.isEmpty()) {
            int i = 0;
            for (String value : values) {
                if (value == null) {
                    sb.append("null");
                } else {
                    sb.append("\"").append(escapeJson(value)).append("\"");
                }
                if (i < values.size() - 1) sb.append(", ");
                i++;
            }
        }
        sb.append("]");
    }

    private static void appendStringObject(StringBuilder sb, Map<String, String> values) {
        sb.append("{");
        if (values != null && !values.isEmpty()) {
            sb.append("\n");
            int i = 0;
            for (Map.Entry<String, String> entry : values.entrySet()) {
                sb.append("    \"").append(escapeJson(entry.getKey())).append("\": ");
                if (entry.getValue() == null) {
                    sb.append("null");
                } else {
                    sb.append("\"").append(escapeJson(entry.getValue())).append("\"");
                }
                if (i < values.size() - 1) sb.append(",");
                sb.append("\n");
                i++;
            }
            sb.append("  ");
        }
        sb.append("}");
    }

    /** Reads character ids with a list of values each. Entries that do not have that form are skipped. */
    private static Map<String, String[]> readCharactersObject(Object raw) {
        Map<String, String[]> characters = new HashMap<>();
        if (!(raw instanceof Map<?, ?> entries)) return characters;
        for (Map.Entry<?, ?> entry : entries.entrySet()) {
            if (!(entry.getValue() instanceof List<?> list) || list.size() < 2) continue;
            String[] values = new String[list.size()];
            for (int i = 0; i < values.length; i++) values[i] = toNullableString(list.get(i));
            characters.put(String.valueOf(entry.getKey()), values);
        }
        return characters;
    }

    private static void appendCharactersObject(StringBuilder sb, Map<String, String[]> characters) {
        sb.append("{");
        if (characters != null && !characters.isEmpty()) {
            sb.append("\n");
            int i = 0;
            for (Map.Entry<String, String[]> entry : characters.entrySet()) {
                String[] arr = entry.getValue();
                sb.append("    \"").append(escapeJson(entry.getKey())).append("\": [");
                if (arr != null && arr.length >= 2) {
                    for (int ai = 0; ai < arr.length; ai++) {
                        if (ai > 0) sb.append(", ");
                        if (arr[ai] == null) {
                            sb.append("null");
                        } else {
                            sb.append("\"").append(escapeJson(arr[ai])).append("\"");
                        }
                    }
                }
                sb.append("]");
                if (i < characters.size() - 1) sb.append(",");
                sb.append("\n");
                i++;
            }
            sb.append("  ");
        }
        sb.append("}");
    }

    private static void appendSettingsObject(StringBuilder sb, VnSaveData.SettingsData settings) {
        sb.append("{\n");
        if (settings != null) {
            sb.append("    \"textSpeed\": ").append(settings.getTextSpeed()).append(",\n");
            sb.append("    \"bgmVolume\": ").append(settings.getBgmVolume()).append(",\n");
            sb.append("    \"sfxVolume\": ").append(settings.getSfxVolume()).append(",\n");
            sb.append("    \"voiceVolume\": ").append(settings.getVoiceVolume()).append(",\n");
            sb.append("    \"autoPlayDelay\": ").append(settings.getAutoPlayDelay()).append(",\n");
            sb.append("    \"skipUnreadText\": ").append(settings.isSkipUnreadText()).append(",\n");
            sb.append("    \"skipAfterChoices\": ").append(settings.isSkipAfterChoices()).append(",\n");
            sb.append("    \"clickRevealBeforeAdvance\": ").append(settings.isClickRevealBeforeAdvance()).append(",\n");
            sb.append("    \"physicsFixedStepMs\": ").append(settings.getPhysicsFixedStepMs()).append(",\n");
            sb.append("    \"physicsMaxSubSteps\": ").append(settings.getPhysicsMaxSubSteps()).append(",\n");
            sb.append("    \"physicsDefaultFriction\": ").append(settings.getPhysicsDefaultFriction()).append(",\n");
            sb.append("    \"displayWidth\": ").append(settings.getDisplayWidth()).append(",\n");
            sb.append("    \"displayHeight\": ").append(settings.getDisplayHeight()).append(",\n");
            sb.append("    \"autoFitResolution\": ").append(settings.isAutoFitResolution()).append(",\n");
            sb.append("    \"accessibilityTheme\": \"").append(escapeJson(settings.getAccessibilityTheme())).append("\",\n");
            sb.append("    \"textToSpeechEnabled\": ").append(settings.isTextToSpeechEnabled()).append(",\n");
            sb.append("    \"uiFontScale\": ").append(settings.getUiFontScale()).append(",\n");
            sb.append("    \"inputProfilePath\": ");
            if (settings.getInputProfilePath() == null) {
                sb.append("null,\n");
            } else {
                sb.append("\"").append(escapeJson(settings.getInputProfilePath())).append("\",\n");
            }
            sb.append("    \"inputProfileSerialized\": ");
            if (settings.getInputProfileSerialized() == null) {
                sb.append("null\n");
            } else {
                sb.append("\"").append(escapeJson(settings.getInputProfileSerialized())).append("\"\n");
            }
        }
        sb.append("  }");
    }

    private static VnSaveData.SettingsData parseSettings(Map<String, Object> map) {
        VnSaveData.SettingsData settings = new VnSaveData.SettingsData();
        if (map == null) return settings;
        
        if (map.containsKey("textSpeed")) {
            settings.setTextSpeed(((Number) map.get("textSpeed")).intValue());
        }
        if (map.containsKey("bgmVolume")) {
            settings.setBgmVolume(((Number) map.get("bgmVolume")).floatValue());
        }
        if (map.containsKey("sfxVolume")) {
            settings.setSfxVolume(((Number) map.get("sfxVolume")).floatValue());
        }
        if (map.containsKey("voiceVolume")) {
            settings.setVoiceVolume(((Number) map.get("voiceVolume")).floatValue());
        }
        if (map.containsKey("autoPlayDelay")) {
            settings.setAutoPlayDelay(((Number) map.get("autoPlayDelay")).longValue());
        }
        if (map.containsKey("skipUnreadText")) {
            settings.setSkipUnreadText(Boolean.TRUE.equals(map.get("skipUnreadText")));
        }
        if (map.containsKey("skipAfterChoices")) {
            settings.setSkipAfterChoices(Boolean.TRUE.equals(map.get("skipAfterChoices")));
        }
        if (map.containsKey("clickRevealBeforeAdvance")) {
            settings.setClickRevealBeforeAdvance(Boolean.TRUE.equals(map.get("clickRevealBeforeAdvance")));
        }
        if (map.containsKey("physicsFixedStepMs")) {
            settings.setPhysicsFixedStepMs(((Number) map.get("physicsFixedStepMs")).longValue());
        }
        if (map.containsKey("physicsMaxSubSteps")) {
            settings.setPhysicsMaxSubSteps(((Number) map.get("physicsMaxSubSteps")).intValue());
        }
        if (map.containsKey("physicsDefaultFriction")) {
            settings.setPhysicsDefaultFriction(((Number) map.get("physicsDefaultFriction")).doubleValue());
        }
        if (map.containsKey("displayWidth")) {
            settings.setDisplayWidth(((Number) map.get("displayWidth")).intValue());
        }
        if (map.containsKey("displayHeight")) {
            settings.setDisplayHeight(((Number) map.get("displayHeight")).intValue());
        }
        if (map.containsKey("autoFitResolution")) {
            settings.setAutoFitResolution(Boolean.TRUE.equals(map.get("autoFitResolution")));
        }
        if (map.containsKey("accessibilityTheme")) {
            settings.setAccessibilityTheme((String) map.get("accessibilityTheme"));
        }
        if (map.containsKey("textToSpeechEnabled")) {
            settings.setTextToSpeechEnabled(Boolean.TRUE.equals(map.get("textToSpeechEnabled")));
        }
        if (map.containsKey("uiFontScale")) {
            settings.setUiFontScale(((Number) map.get("uiFontScale")).doubleValue());
        }
        if (map.containsKey("inputProfilePath")) {
            settings.setInputProfilePath((String) map.get("inputProfilePath"));
        }
        if (map.containsKey("inputProfileSerialized")) {
            settings.setInputProfileSerialized((String) map.get("inputProfileSerialized"));
        }
        return settings;
    }

    private static String serializeToBase64(Object value) throws IOException {
        if (value == null) return null;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
                oos.writeObject(value);
            }
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException | RuntimeException e) {
            throw new IOException("Custom game state could not be saved: " + e, e);
        }
    }

    private static Object deserializeFromBase64(String encoded) throws IOException {
        if (encoded == null || encoded.isBlank()) return null;
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            return VnSaveTypes.read(bytes);
        } catch (ClassNotFoundException | RuntimeException e) {
            throw new IOException("Custom game state could not be loaded", e);
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    // --- Minimal JSON parser ---

    /** Only a syntax failure permits autosave recovery. An incompatible payload must stay in place. */
    static final class MalformedJsonException extends IOException {
        private static final long serialVersionUID = 1L;

        MalformedJsonException(Exception cause) {
            super(cause.getMessage(), cause);
        }
    }

    private static Map<String, Object> parseJsonObject(String json) throws IOException {
        try {
            JsonParser parser = new JsonParser(json);
            Map<String, Object> object = parser.parseObject();
            parser.skipWhitespace();
            if (parser.pos != parser.json.length()) throw new IOException("Unexpected data after save");
            return object;
        } catch (NumberFormatException e) {
            // A valid JSON integer can exceed the range of this engine's number types.
            throw new IOException("Unsupported numeric value in save", e);
        } catch (IOException e) {
            throw new MalformedJsonException(e);
        }
    }

    private static class JsonParser {
        private final String json;
        private int pos;

        JsonParser(String json) {
            this.json = json.trim();
            this.pos = 0;
        }

        Map<String, Object> parseObject() throws IOException {
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            expect('{');
            skipWhitespace();
            
            if (peek() == '}') {
                pos++;
                return map;
            }
            
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                
                if (peek() == '}') {
                    pos++;
                    break;
                }
                expect(',');
            }
            
            return map;
        }

        List<Object> parseArray() throws IOException {
            List<Object> list = new ArrayList<>();
            expect('[');
            skipWhitespace();
            
            if (peek() == ']') {
                pos++;
                return list;
            }
            
            while (true) {
                skipWhitespace();
                list.add(parseValue());
                skipWhitespace();
                
                if (peek() == ']') {
                    pos++;
                    break;
                }
                expect(',');
            }
            
            return list;
        }

        Object parseValue() throws IOException {
            skipWhitespace();
            char c = peek();
            
            if (c == '"') return parseString();
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == 't' || c == 'f') return parseBoolean();
            if (c == 'n') return parseNull();
            if (c == '-' || Character.isDigit(c)) return parseNumber();
            
            throw new IOException("Unexpected character: " + c + " at position " + pos);
        }

        String parseString() throws IOException {
            expect('"');
            StringBuilder sb = new StringBuilder();
            
            while (pos < json.length()) {
                char c = json.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    if (pos >= json.length()) throw new IOException("Unexpected end of string");
                    char escaped = json.charAt(pos++);
                    switch (escaped) {
                        case '"', '\\', '/' -> sb.append(escaped);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > json.length()) throw new IOException("Invalid unicode escape");
                            String hex = json.substring(pos, pos + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                        }
                        default -> throw new IOException("Invalid escape: \\" + escaped);
                    }
                } else {
                    sb.append(c);
                }
            }
            
            throw new IOException("Unterminated string");
        }

        Number parseNumber() throws IOException {
            int start = pos;
            if (peek() == '-') pos++;
            
            while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
            
            boolean isDouble = false;
            if (pos < json.length() && json.charAt(pos) == '.') {
                isDouble = true;
                pos++;
                while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
            }
            if (pos < json.length() && (json.charAt(pos) == 'e' || json.charAt(pos) == 'E')) {
                isDouble = true;
                pos++;
                if (pos < json.length() && (json.charAt(pos) == '+' || json.charAt(pos) == '-')) pos++;
                while (pos < json.length() && Character.isDigit(json.charAt(pos))) pos++;
            }
            
            String numStr = json.substring(start, pos);
            // A conditional expression would promote whole numbers to double.
            if (isDouble) return Double.parseDouble(numStr);
            long whole = Long.parseLong(numStr);
            if (whole >= Integer.MIN_VALUE && whole <= Integer.MAX_VALUE) return (int) whole;
            return whole;
        }

        Boolean parseBoolean() throws IOException {
            if (json.startsWith("true", pos)) {
                pos += 4;
                return true;
            }
            if (json.startsWith("false", pos)) {
                pos += 5;
                return false;
            }
            throw new IOException("Expected boolean at position " + pos);
        }

        Object parseNull() throws IOException {
            if (json.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IOException("Expected null at position " + pos);
        }

        void expect(char c) throws IOException {
            if (pos >= json.length() || json.charAt(pos) != c) {
                throw new IOException("Expected '" + c + "' at position " + pos);
            }
            pos++;
        }

        char peek() {
            return pos < json.length() ? json.charAt(pos) : 0;
        }

        void skipWhitespace() {
            while (pos < json.length() && Character.isWhitespace(json.charAt(pos))) {
                pos++;
            }
        }
    }
}
