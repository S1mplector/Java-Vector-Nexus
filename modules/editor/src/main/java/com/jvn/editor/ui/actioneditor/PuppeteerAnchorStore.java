package com.jvn.editor.ui.actioneditor;

import com.jvn.core.io.PropertiesFiles;
import com.jvn.core.text.TextValues;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Saves the named {@link Anchor}s of a project's entities to
 * {@code <projectRoot>/config/puppeteer/anchors.properties} and loads them again.
 *
 * <p>Failures are logged but not reported to the caller, because anchors shouldn't keep a timeline from being
 * opened or saved. There is one file for all timelines of a project.
 *
 * <p>Format per anchor:
 * <pre>
 * anchor.count=N
 * anchor.0.entity=arm
 * anchor.0.name=elbow
 * anchor.0.x=0.512345
 * anchor.0.y=0.678901
 * anchor.0.relative=true
 * </pre>
 */
public final class PuppeteerAnchorStore {
    private static final Logger log = LoggerFactory.getLogger(PuppeteerAnchorStore.class);

    private static final String FILENAME = "anchors.properties";

    private PuppeteerAnchorStore() {}

    // ── Save ─────────────────────────────────────────────────────────────────

    /**
     * Saves all named anchors of a project and replaces the file. If the project has none, the file is deleted.
     * Failures are logged.
     *
     * @param projectRoot folder of the project; {@code null} does nothing
     * @param project project with the anchors; {@code null} does nothing
     */
    public static void save(File projectRoot, AnimationProject project) {
        if (projectRoot == null || project == null) return;
        Map<String, Map<String, Anchor>> allAnchors = project.getEntityAnchorsView();
        if (allAnchors == null || allAnchors.isEmpty()) {
            deleteFile(projectRoot);
            return;
        }

        Properties props = new Properties();
        int idx = 0;
        for (Map.Entry<String, Map<String, Anchor>> entityEntry : allAnchors.entrySet()) {
            String entityName = entityEntry.getKey();
            Map<String, Anchor> anchors = entityEntry.getValue();
            if (anchors == null || anchors.isEmpty()) continue;
            for (Anchor a : anchors.values()) {
                String pfx = "anchor." + idx;
                props.setProperty(pfx + ".entity",   escape(entityName));
                props.setProperty(pfx + ".name",     escape(a.getName()));
                props.setProperty(pfx + ".x",        Double.toString(a.getX()));
                props.setProperty(pfx + ".y",        Double.toString(a.getY()));
                props.setProperty(pfx + ".relative", Boolean.toString(a.isRelative()));
                idx++;
            }
        }
        props.setProperty("anchor.count", Integer.toString(idx));

        try {
            Path dir = projectRoot.toPath().resolve("config").resolve("puppeteer");
            PropertiesFiles.store(dir.resolve(FILENAME), props, "Puppeteer named anchors");
        } catch (IOException e) {
            log.warn("Could not save Puppeteer anchors: {}", e.toString());
        }
    }

    // ── Load ─────────────────────────────────────────────────────────────────

    /**
     * Loads the anchors and replaces those that the project has. If the file is missing or lists no anchors,
     * the project stays as it is. A file that can't be read is copied before it can be overwritten, see
     * {@link PropertiesFiles#keepUnreadableCopy}. Anchors without an entity or name are left out, and missing
     * positions are 0.5.
     *
     * @param projectRoot folder of the project; {@code null} does nothing
     * @param project project to change; {@code null} does nothing
     */
    public static void load(File projectRoot, AnimationProject project) {
        if (projectRoot == null || project == null) return;
        File file = resolveFile(projectRoot);
        if (file == null || !file.isFile()) return;

        Properties props;
        try {
            props = PropertiesFiles.load(file.toPath());
        } catch (IOException e) {
            log.warn("Could not read Puppeteer anchors: {}", e.toString());
            // Closing Puppeteer saves over or deletes this file.
            PropertiesFiles.keepUnreadableCopy(file.toPath());
            return;
        }

        int count = parseInt(props.getProperty("anchor.count"), 0);
        if (count <= 0) return;

        project.clearAllAnchors();
        for (int i = 0; i < count; i++) {
            String pfx  = "anchor." + i;
            String entity = unescape(props.getProperty(pfx + ".entity", ""));
            String name   = unescape(props.getProperty(pfx + ".name", ""));
            if (entity.isEmpty() || name.isEmpty()) continue;
            double x        = TextValues.parseDouble(props.getProperty(pfx + ".x"), 0.5);
            double y        = TextValues.parseDouble(props.getProperty(pfx + ".y"), 0.5);
            boolean relative = Boolean.parseBoolean(props.getProperty(pfx + ".relative", "true"));
            project.setAnchor(entity, new Anchor(name, x, y, relative));
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Deletes the file if it exists. A failure is ignored. */
    private static void deleteFile(File projectRoot) {
        try {
            File f = resolveFile(projectRoot);
            if (f != null && f.isFile()) f.delete();
        } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
            }
    }

    /** Returns where the file is, whether it exists or not. */
    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config").resolve("puppeteer").resolve(FILENAME).toFile();
    }

    /** Escapes backslashes, line breaks and equals signs of a name. {@code null} gives an empty text. */
    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\n", "\\n").replace("=", "\\=");
    }

    /**
     * Reads a text written by {@link #escape}. {@code null} gives an empty text.
     *
     * <p>The three replacements run one after another over the whole text, so a name with a backslash directly
     * before an {@code n} or an equals sign isn't restored. For example, a backslash followed by {@code n}
     * comes back as a backslash followed by a line break.
     */
    private static String unescape(String s) {
        if (s == null) return "";
        return s.replace("\\=", "=").replace("\\n", "\n").replace("\\\\", "\\");
    }

    /** Reads a whole number, or returns the default if it is missing or malformed. */
    private static int parseInt(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
    }
}
