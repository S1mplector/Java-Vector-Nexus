package com.jvn.editor.ui.actioneditor;

import com.jvn.core.io.PropertiesFiles;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Persists Puppeteer workspace state (split-pane divider positions, recent timelines)
 * to {@code <projectRoot>/config/puppeteer/workspace.properties}.
 *
 * <p>All operations are best-effort — IO failures are swallowed and the editor continues
 * with default layout. Loading from a non-existent file returns an empty prefs instance.
 */
public final class PuppeteerWorkspacePrefs {
    public static final String DIVIDER_TOP = "divider.top";          // left pane vs preview
    public static final String DIVIDER_BOTTOM = "divider.bottom";    // keyframe editor vs timeline
    public static final String DIVIDER_CONTENT = "divider.content";  // top half vs bottom half
    public static final String DIVIDER_CODE_PANE = "divider.codePane"; // workspace vs code pane
    public static final String DIVIDER_TOOLBAR = "divider.toolbar";  // toolbar vs workspace
    public static final String DIVIDER_PREVIEW_FOCUS = "divider.previewFocus"; // preview vs timeline in focused mode

    public static final String KEY_VIEWPORT_PAN_X = "viewport.panX";
    public static final String KEY_VIEWPORT_PAN_Y = "viewport.panY";
    public static final String KEY_VIEWPORT_ZOOM = "viewport.zoom";
    public static final String KEY_TIMELINE_PLAYHEAD = "timeline.playhead";
    public static final String KEY_TOP_TOOLBAR_VISIBLE = "toolbar.visible";
    public static final String KEY_TOOLBAR_LAYOUT_MODE = "toolbar.layoutMode";
    public static final String KEY_UI_SCALE = "ui.scale";
    public static final String KEY_DOCK_SLOT_PREFIX = "dock.slot.";
    public static final String KEY_DOCK_TOOLBAR_ORDER = "dock.toolbarOrder";
    public static final String KEY_DOCK_HIDDEN_ITEMS = "dock.hiddenItems";
    public static final String KEY_DOCK_DYNAMIC_SLOTS = "dock.dynamicSlots";
    public static final String KEY_FLOATING_DOCKER_PREFIX = "floatingDocker.";
    public static final String KEY_FLOATING_DOCKER_SNAP_LINKS = "floatingDocker.snapLinks";
    public static final String KEY_EDGE_BAR_ENABLED = "edgeBar.enabled";
    public static final String KEY_EDGE_BAR_EDGE = "edgeBar.edge";
    public static final String KEY_EDGE_BAR_OFFSET = "edgeBar.offset";
    public static final String KEY_EDGE_BAR_WIDTH = "edgeBar.width";
    public static final String KEY_EDGE_BAR_HEIGHT = "edgeBar.height";
    public static final String KEY_EDGE_BAR_ITEMS = "edgeBar.items";
    public static final String KEY_WORKSPACE_PRESET_ORDER = "workspacePreset.order";
    public static final String KEY_WORKSPACE_PRESET_PREFIX = "workspacePreset.";

    private static final String RECENT_KEY = "recent.timelines";
    private static final String RECENT_RECORD_DELIM = ";;";
    private static final String RECENT_FIELD_DELIM = "||";
    private static final int MAX_RECENT = 12;

    private final File projectRoot;
    private final Map<String, String> entries = new LinkedHashMap<>();
    private final List<RecentTimeline> recent = new ArrayList<>();

    private PuppeteerWorkspacePrefs(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    public static PuppeteerWorkspacePrefs transientPrefs() {
        return new PuppeteerWorkspacePrefs(null);
    }

    public static PuppeteerWorkspacePrefs load(File projectRoot) {
        PuppeteerWorkspacePrefs prefs = new PuppeteerWorkspacePrefs(projectRoot);
        File file = resolveFile(projectRoot);
        if (file == null || !file.isFile()) return prefs;
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file.toPath())) {
            props.load(in);
        } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
            return prefs;
        }
        for (String name : props.stringPropertyNames()) {
            prefs.entries.put(name, props.getProperty(name));
        }
        prefs.parseRecent(props.getProperty(RECENT_KEY, ""));
        return prefs;
    }

    public Optional<Double> getDivider(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        try {
            double v = Double.parseDouble(raw.trim());
            if (v < 0.0 || v > 1.0 || Double.isNaN(v)) return Optional.empty();
            return Optional.of(v);
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    public void setDivider(String key, double value) {
        if (key == null || key.isBlank()) return;
        if (Double.isNaN(value) || value < 0.0 || value > 1.0) return;
        entries.put(key, String.format(java.util.Locale.ROOT, "%.4f", value));
    }

    public Optional<Double> getDouble(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        try {
            double v = Double.parseDouble(raw.trim());
            if (Double.isNaN(v)) return Optional.empty();
            return Optional.of(v);
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    public void setDouble(String key, double value) {
        if (key == null || key.isBlank()) return;
        if (Double.isNaN(value)) return;
        entries.put(key, String.format(java.util.Locale.ROOT, "%.4f", value));
    }

    public Optional<Long> getLong(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        try {
            return Optional.of(Long.parseLong(raw.trim()));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    public void setLong(String key, long value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, Long.toString(value));
    }

    public Optional<Boolean> getBoolean(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(normalized)) return Optional.of(true);
        if ("false".equals(normalized)) return Optional.of(false);
        return Optional.empty();
    }

    public void setBoolean(String key, boolean value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, Boolean.toString(value));
    }

    public Optional<String> getString(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        String value = entries.get(key);
        return value == null ? Optional.empty() : Optional.of(value);
    }

    public void setString(String key, String value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, value == null ? "" : value);
    }

    public void remove(String key) {
        if (key == null || key.isBlank()) return;
        entries.remove(key);
    }

    public void removeKeysStartingWith(String prefix) {
        if (prefix == null || prefix.isBlank()) return;
        entries.keySet().removeIf(key -> key.startsWith(prefix));
    }

    public Map<String, String> snapshotEntries() {
        return new LinkedHashMap<>(entries);
    }

    public List<RecentTimeline> getRecent() {
        return List.copyOf(recent);
    }

    public void pushRecent(String name, File jesFile) {
        if (name == null || name.isBlank()) return;
        String trimmed = name.trim();
        String absPath = jesFile == null ? "" : jesFile.getAbsolutePath();
        recent.removeIf(r -> r.name().equalsIgnoreCase(trimmed));
        recent.add(0, new RecentTimeline(trimmed, absPath, System.currentTimeMillis()));
        while (recent.size() > MAX_RECENT) {
            recent.remove(recent.size() - 1);
        }
    }

    public boolean save() {
        if (projectRoot == null) return false;
        try {
            Path dir = projectRoot.toPath().resolve("config").resolve("puppeteer");
            Files.createDirectories(dir);
            Path file = dir.resolve("workspace.properties");
            Properties props = new Properties();
            props.putAll(entries);
            props.setProperty(RECENT_KEY, formatRecent());
            PropertiesFiles.store(file, props, "Puppeteer workspace preferences");
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    private void parseRecent(String raw) {
        recent.clear();
        if (raw == null || raw.isBlank()) return;
        for (String entry : raw.split(java.util.regex.Pattern.quote(RECENT_RECORD_DELIM))) {
            String[] parts = entry.split(java.util.regex.Pattern.quote(RECENT_FIELD_DELIM));
            if (parts.length < 1) continue;
            String name = parts[0].trim();
            if (name.isEmpty()) continue;
            String path = parts.length > 1 ? parts[1].trim() : "";
            long lastUsed = 0L;
            if (parts.length > 2) {
                try { lastUsed = Long.parseLong(parts[2].trim()); } catch (NumberFormatException ignored) { // reason: malformed numeric text input; caller uses fallback value
        }
            }
            recent.add(new RecentTimeline(name, path, lastUsed));
        }
    }

    private String formatRecent() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < recent.size(); i++) {
            if (i > 0) sb.append(RECENT_RECORD_DELIM);
            RecentTimeline r = recent.get(i);
            sb.append(r.name()).append(RECENT_FIELD_DELIM)
              .append(r.absolutePath() == null ? "" : r.absolutePath())
              .append(RECENT_FIELD_DELIM)
              .append(r.lastUsedMs());
        }
        return sb.toString();
    }

    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config").resolve("puppeteer").resolve("workspace.properties").toFile();
    }

    public record RecentTimeline(String name, String absolutePath, long lastUsedMs) {
        public File file() {
            return absolutePath == null || absolutePath.isBlank() ? null : new File(absolutePath);
        }
    }
}
