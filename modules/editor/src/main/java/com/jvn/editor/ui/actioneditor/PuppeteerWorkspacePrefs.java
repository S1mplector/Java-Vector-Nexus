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
 * The state of the Puppeteer window that belongs to a project and not to a timeline: positions of the dividers
 * and floating toolbars, view and playhead, saved workspace layouts and the list of recent timelines. It is
 * stored in {@code <projectRoot>/config/puppeteer/workspace.properties}.
 *
 * <p>Values are kept as text under a key. A getter returns an empty result if the key is missing or its value
 * can't be read as the requested type, so the caller falls back to its default layout. Setters ignore blank
 * keys and only change this object; {@link #save()} writes the file.
 *
 * <p>Losing this file does no harm to the project, so problems while reading or writing it are not reported to
 * the user. The object isn't safe for use by several threads at once.
 */
public final class PuppeteerWorkspacePrefs {
    public static final String DIVIDER_TOP_RIGHT = "divider.top.right";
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
    /** Prefix of the keys for docked panels; the id of a slot follows. */
    public static final String KEY_DOCK_SLOT_PREFIX = "dock.slot.";
    public static final String KEY_DOCK_TOOLBAR_ORDER = "dock.toolbarOrder";
    public static final String KEY_DOCK_HIDDEN_ITEMS = "dock.hiddenItems";
    public static final String KEY_DOCK_DYNAMIC_SLOTS = "dock.dynamicSlots";
    /** Prefix of the keys for floating toolbars; the id of a toolbar and the name of the value follow. */
    public static final String KEY_FLOATING_DOCKER_PREFIX = "floatingDocker.";
    public static final String KEY_FLOATING_DOCKER_SNAP_LINKS = "floatingDocker.snapLinks";
    public static final String KEY_EDGE_BAR_ENABLED = "edgeBar.enabled";
    public static final String KEY_EDGE_BAR_EDGE = "edgeBar.edge";
    public static final String KEY_EDGE_BAR_OFFSET = "edgeBar.offset";
    public static final String KEY_EDGE_BAR_WIDTH = "edgeBar.width";
    public static final String KEY_EDGE_BAR_HEIGHT = "edgeBar.height";
    public static final String KEY_EDGE_BAR_ITEMS = "edgeBar.items";
    public static final String KEY_WORKSPACE_PRESET_ORDER = "workspacePreset.order";
    /** Prefix of the keys for saved workspace layouts. */
    public static final String KEY_WORKSPACE_PRESET_PREFIX = "workspacePreset.";

    /** Key of the list of recent timelines, see {@link #formatRecent()}. */
    private static final String RECENT_KEY = "recent.timelines";
    /** Separates two recent timelines in the file. */
    private static final String RECENT_RECORD_DELIM = ";;";
    /** Separates name, path and time of a recent timeline in the file. */
    private static final String RECENT_FIELD_DELIM = "||";
    /** Number of recent timelines that are remembered. */
    private static final int MAX_RECENT = 12;

    private final File projectRoot;
    private final Map<String, String> entries = new LinkedHashMap<>();
    private final List<RecentTimeline> recent = new ArrayList<>();

    /** Creates an empty instance for a project folder, or one that can't be saved if it is {@code null}. */
    private PuppeteerWorkspacePrefs(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    /**
     * Returns an empty instance that belongs to no project. It works like any other, but {@link #save()} does
     * nothing.
     */
    public static PuppeteerWorkspacePrefs transientPrefs() {
        return new PuppeteerWorkspacePrefs(null);
    }

    /**
     * Reads the settings of a project. The result is empty if there is no file yet or it can't be read.
     *
     * @param projectRoot project folder; {@code null} gives an instance that can't be saved
     */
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

    /** Returns the position of a divider, from 0 to 1. A stored value outside this range counts as missing. */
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

    /**
     * Stores the position of a divider with four decimals. Values outside 0 to 1 are ignored, so that a split
     * pane that isn't laid out yet can't store nonsense.
     */
    public void setDivider(String key, double value) {
        if (key == null || key.isBlank()) return;
        if (Double.isNaN(value) || value < 0.0 || value > 1.0) return;
        entries.put(key, String.format(java.util.Locale.ROOT, "%.4f", value));
    }

    /**
     * Returns a number, or an empty result if it is missing or not a number. Unlike {@link #getDivider}, it
     * accepts any range.
     */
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

    /** Stores a number with four decimals. {@code NaN} is ignored. */
    public void setDouble(String key, double value) {
        if (key == null || key.isBlank()) return;
        if (Double.isNaN(value)) return;
        entries.put(key, String.format(java.util.Locale.ROOT, "%.4f", value));
    }

    /** Returns a whole number, or an empty result if it is missing or has another format. */
    public Optional<Long> getLong(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        try {
            return Optional.of(Long.parseLong(raw.trim()));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /** Stores a whole number. */
    public void setLong(String key, long value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, Long.toString(value));
    }

    /** Returns a yes or no value. Only {@code true} and {@code false} are understood, in upper or lower case. */
    public Optional<Boolean> getBoolean(String key) {
        String raw = entries.get(key);
        if (raw == null) return Optional.empty();
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(normalized)) return Optional.of(true);
        if ("false".equals(normalized)) return Optional.of(false);
        return Optional.empty();
    }

    /** Stores a yes or no value. */
    public void setBoolean(String key, boolean value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, Boolean.toString(value));
    }

    /** Returns a stored text unchanged. It can be empty, which differs from a missing key. */
    public Optional<String> getString(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        String value = entries.get(key);
        return value == null ? Optional.empty() : Optional.of(value);
    }

    /** Stores a text. {@code null} is stored as an empty text; to delete a key, use {@link #remove}. */
    public void setString(String key, String value) {
        if (key == null || key.isBlank()) return;
        entries.put(key, value == null ? "" : value);
    }

    /** Deletes a value, so that its getter returns an empty result again. */
    public void remove(String key) {
        if (key == null || key.isBlank()) return;
        entries.remove(key);
    }

    /**
     * Deletes all values whose key starts with a text, for example everything about one saved layout. A blank
     * text deletes nothing.
     */
    public void removeKeysStartingWith(String prefix) {
        if (prefix == null || prefix.isBlank()) return;
        entries.keySet().removeIf(key -> key.startsWith(prefix));
    }

    /**
     * Returns a copy of all values. The recent timelines are only in it in the form in which they were read
     * from the file.
     */
    public Map<String, String> snapshotEntries() {
        return new LinkedHashMap<>(entries);
    }

    /** Returns a copy of the recent timelines, the last used first. */
    public List<RecentTimeline> getRecent() {
        return List.copyOf(recent);
    }

    /**
     * Puts a timeline at the top of the recent ones with the current time. An older entry with the same name in
     * any case is removed, and only the 12 newest are kept.
     *
     * @param name name of the timeline; a blank one is ignored
     * @param jesFile file of the timeline, or {@code null} if it has none
     */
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

    /**
     * Writes all values to the project, creating the folder if necessary.
     *
     * @return whether it was written; false for an instance without a project and if the file can't be written
     */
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

    /**
     * Replaces the recent timelines with those of a stored text. Entries without a name are skipped. A missing
     * path becomes empty and a time that can't be read becomes 0.
     */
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

    /**
     * Returns the recent timelines as one text in the form {@code name||path||time;;name||path||time}. The
     * separators aren't escaped, so a name must not contain them.
     */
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

    /** Returns the settings file of a project, or {@code null} without a project folder. */
    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config").resolve("puppeteer").resolve("workspace.properties").toFile();
    }

    /**
     * A timeline that was used before.
     *
     * @param name name of the timeline
     * @param absolutePath path of its file, or empty if it has none
     * @param lastUsedMs time of the last use in milliseconds since 1970, or 0 if it isn't known
     */
    public record RecentTimeline(String name, String absolutePath, long lastUsedMs) {
        /** Returns the timeline's file, which may no longer exist, or {@code null} if it has none. */
        public File file() {
            return absolutePath == null || absolutePath.isBlank() ? null : new File(absolutePath);
        }
    }
}
