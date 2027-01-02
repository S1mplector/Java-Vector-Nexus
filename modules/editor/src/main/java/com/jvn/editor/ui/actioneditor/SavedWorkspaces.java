package com.jvn.editor.ui.actioneditor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The layouts of the Puppeteer window that the user has saved under a name. They are kept in the workspace preferences
 * of a project, next to the current layout.
 *
 * <p>Each one consists of a name and all values of the layout as one text, stored under an id made from the name.
 * Distinct names with the same base id get numbered suffixes. The object is only a view of the
 * preferences, so it can be created whenever it is needed.
 */
final class SavedWorkspaces {
    private static final Logger log = LoggerFactory.getLogger(SavedWorkspaces.class);
    private static final String NAME_SUFFIX = ".name";
    private static final String LAYOUT_SUFFIX = ".payload";

    /** The values that make up a layout. The view of the scene and the playhead don't belong to it. */
    private static final List<String> LAYOUT_KEYS = List.of(
        PuppeteerWorkspacePrefs.DIVIDER_TOP,
        PuppeteerWorkspacePrefs.DIVIDER_TOP_RIGHT,
        PuppeteerWorkspacePrefs.DIVIDER_BOTTOM,
        PuppeteerWorkspacePrefs.DIVIDER_CONTENT,
        PuppeteerWorkspacePrefs.DIVIDER_CODE_PANE,
        PuppeteerWorkspacePrefs.DIVIDER_TOOLBAR,
        PuppeteerWorkspacePrefs.DIVIDER_PREVIEW_FOCUS,
        PuppeteerWorkspacePrefs.KEY_TOP_TOOLBAR_VISIBLE,
        PuppeteerWorkspacePrefs.KEY_TOOLBAR_LAYOUT_MODE,
        PuppeteerWorkspacePrefs.KEY_UI_SCALE,
        PuppeteerWorkspacePrefs.KEY_DOCK_TOOLBAR_ORDER,
        PuppeteerWorkspacePrefs.KEY_DOCK_HIDDEN_ITEMS,
        PuppeteerWorkspacePrefs.KEY_DOCK_DYNAMIC_SLOTS,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ENABLED,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_EDGE,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_OFFSET,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_WIDTH,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_HEIGHT,
        PuppeteerWorkspacePrefs.KEY_EDGE_BAR_ITEMS);

    /**
     * A saved layout.
     *
     * @param id identifies it in the preferences
     * @param name name given by the user, or the id if it is missing
     */
    record Entry(String id, String name) {}

    private final PuppeteerWorkspacePrefs prefs;

    /** @param prefs the preferences of the project, which each change also writes to their file */
    SavedWorkspaces(PuppeteerWorkspacePrefs prefs) {
        this.prefs = prefs;
    }

    /** Returns the saved layouts, the oldest first. Ids without a layout are left out. */
    List<Entry> list() {
        return ids().stream().map(id -> new Entry(id, prefs.getString(key(id, NAME_SUFFIX)).orElse(id))).toList();
    }

    private List<String> ids() {
        return DockLayoutFormat.parseDockIdList(
                prefs.getString(PuppeteerWorkspacePrefs.KEY_WORKSPACE_PRESET_ORDER).orElse("")).stream()
            .filter(id -> prefs.getString(key(id, LAYOUT_SUFFIX)).isPresent()).toList();
    }

    /**
     * Saves a layout at the end of the list, or in the place of one with the same id.
     *
     * @param name name given by the user; a blank one is ignored
     * @param layout everything the window saves about itself. The view of the scene and the playhead are removed from
     *     it, because they belong to what the user is working on.
     */
    void save(String name, PuppeteerWorkspacePrefs layout) {
        if (name.isBlank()) return;
        layout.remove(PuppeteerWorkspacePrefs.KEY_VIEWPORT_PAN_X);
        layout.remove(PuppeteerWorkspacePrefs.KEY_VIEWPORT_PAN_Y);
        layout.remove(PuppeteerWorkspacePrefs.KEY_VIEWPORT_ZOOM);
        layout.remove(PuppeteerWorkspacePrefs.KEY_TIMELINE_PLAYHEAD);
        String id = storageId(name.trim());
        prefs.setString(key(id, NAME_SUFFIX), name.trim());
        prefs.setString(key(id, LAYOUT_SUFFIX), encode(layout));
        List<String> order = new ArrayList<>(ids());
        if (!order.contains(id)) order.add(id);
        saveOrder(order);
    }

    private String storageId(String name) {
        var entries = list();
        var used = new java.util.HashSet<String>();
        for (Entry entry : entries) {
            if (entry.name().equalsIgnoreCase(name)) return entry.id();
            used.add(entry.id());
        }
        String base = idFor(name);
        String candidate = base;
        for (int suffix = 2; used.contains(candidate); suffix++) candidate = base + "-" + suffix;
        return candidate;
    }

    /** Deletes a layout. The current layout of the window doesn't change. */
    void delete(String id) {
        prefs.remove(key(id, NAME_SUFFIX));
        prefs.remove(key(id, LAYOUT_SUFFIX));
        saveOrder(ids());
    }

    private void saveOrder(List<String> ids) {
        prefs.setString(PuppeteerWorkspacePrefs.KEY_WORKSPACE_PRESET_ORDER, DockLayoutFormat.formatDockIdList(ids));
        prefs.save();
    }

    /**
     * Replaces the current layout in the preferences with a saved one. The window still has to read them.
     *
     * @return whether it was replaced; false if there is no such layout or it can't be read, and then nothing changes
     */
    boolean makeCurrent(String id) {
        Properties layout = new Properties();
        try {
            byte[] bytes = Base64.getDecoder().decode(prefs.getString(key(id, LAYOUT_SUFFIX)).orElse("").trim());
            if (bytes.length == 0) return false;
            layout.load(new ByteArrayInputStream(bytes));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("The saved Puppeteer workspace {} can't be read", id, e);
            return false;
        }
        LAYOUT_KEYS.forEach(prefs::remove);
        prefs.removeKeysStartingWith(PuppeteerWorkspacePrefs.KEY_DOCK_SLOT_PREFIX);
        prefs.removeKeysStartingWith(PuppeteerWorkspacePrefs.KEY_FLOATING_DOCKER_PREFIX);
        for (String key : layout.stringPropertyNames()) prefs.setString(key, layout.getProperty(key));
        prefs.save();
        return true;
    }

    /** Returns all values as a properties file in Base64, so that they fit in one value of the preferences. */
    private static String encode(PuppeteerWorkspacePrefs layout) {
        Properties properties = new Properties();
        properties.putAll(layout.snapshotEntries());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            properties.store(out, "Puppeteer workspace preset");
        } catch (IOException e) {
            throw new UncheckedIOException("Writing to memory failed", e);
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static String key(String id, String suffix) {
        return PuppeteerWorkspacePrefs.KEY_WORKSPACE_PRESET_PREFIX + id + suffix;
    }

    /**
     * Returns the id for a name: its letters a to z in lower case and its digits, with a hyphen for everything between
     * them. A name without any of them becomes "workspace".
     */
    static String idFor(String name) {
        String id = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return id.isEmpty() ? "workspace" : id;
    }
}
