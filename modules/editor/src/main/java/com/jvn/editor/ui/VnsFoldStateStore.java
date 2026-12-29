package com.jvn.editor.ui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Remembers which timelines are folded in each script of a project, in the file
 * {@code config/editor/timeline-folds.properties}. Problems with the file aren't reported, because only the
 * folding would be lost.
 */
public final class VnsFoldStateStore {
    private static final String BLOCK_DELIM = ";;";
    private static final String FIELD_DELIM = "||";

    /** Folder of the project, or {@code null} if nothing can be saved. */
    private final File projectRoot;
    private final Map<String, List<FoldedBlockKey>> byScript = new LinkedHashMap<>();

    private VnsFoldStateStore(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    /**
     * Reads the file of a project.
     *
     * @param projectRoot folder of the project; may be {@code null}
     * @return the store, which is empty if there is no readable file
     */
    public static VnsFoldStateStore load(File projectRoot) {
        VnsFoldStateStore store = new VnsFoldStateStore(projectRoot);
        File file = resolveFile(projectRoot);
        if (file == null || !file.isFile()) return store;
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file.toPath())) {
            props.load(in);
        } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains empty
            return store;
        }
        for (String scriptPath : props.stringPropertyNames()) {
            store.byScript.put(scriptPath, parseBlocks(props.getProperty(scriptPath)));
        }
        return store;
    }

    /**
     * Returns the folded timelines of a script, or an empty list.
     *
     * @param scriptRelativePath path of the script in the project
     */
    public List<FoldedBlockKey> getFoldedBlocks(String scriptRelativePath) {
        if (scriptRelativePath == null) return List.of();
        return List.copyOf(byScript.getOrDefault(scriptRelativePath, List.of()));
    }

    /**
     * Sets the folded timelines of a script. Nothing is written before {@link #save()}.
     *
     * @param scriptRelativePath path of the script in the project. A blank one changes nothing.
     * @param keys the folded ones; none or {@code null} removes the script
     */
    public void setFoldedBlocks(String scriptRelativePath, List<FoldedBlockKey> keys) {
        if (scriptRelativePath == null || scriptRelativePath.isBlank()) return;
        if (keys == null || keys.isEmpty()) {
            byScript.remove(scriptRelativePath);
        } else {
            byScript.put(scriptRelativePath, List.copyOf(keys));
        }
    }

    /**
     * Writes the file and creates its folder if necessary.
     *
     * @return {@code false} if there is no project or writing fails
     */
    public boolean save() {
        if (projectRoot == null) return false;
        try {
            Path dir = projectRoot.toPath().resolve("config").resolve("editor");
            Files.createDirectories(dir);
            Path file = dir.resolve("timeline-folds.properties");
            Properties props = new Properties();
            for (Map.Entry<String, List<FoldedBlockKey>> entry : byScript.entrySet()) {
                props.setProperty(entry.getKey(), formatBlocks(entry.getValue()));
            }
            EditorFiles.storeProperties(file, props, "VNS timeline fold state");
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    /** Reads the timelines of a script. Invalid entries are left out. */
    private static List<FoldedBlockKey> parseBlocks(String raw) {
        List<FoldedBlockKey> keys = new ArrayList<>();
        if (raw == null || raw.isBlank()) return keys;
        for (String entry : raw.split(Pattern.quote(BLOCK_DELIM))) {
            String[] parts = entry.split(Pattern.quote(FIELD_DELIM));
            if (parts.length < 2) continue;
            try {
                int ordinal = Integer.parseInt(parts[0].trim());
                String headerHash = parts[1].trim();
                if (headerHash.isEmpty()) continue;
                keys.add(new FoldedBlockKey(ordinal, headerHash));
            } catch (NumberFormatException ignored) {
                // reason: malformed numeric text input; skip this entry
            }
        }
        return keys;
    }

    /** Returns the timelines of a script in the form that {@link #parseBlocks} reads. */
    private static String formatBlocks(List<FoldedBlockKey> keys) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) sb.append(BLOCK_DELIM);
            FoldedBlockKey key = keys.get(i);
            sb.append(key.ordinal()).append(FIELD_DELIM).append(key.headerHash());
        }
        return sb.toString();
    }

    /** Returns the file of a project, or {@code null} without a project. */
    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config").resolve("editor").resolve("timeline-folds.properties").toFile();
    }

    /**
     * Identifies a timeline without its line numbers, so that it is still found after other lines have changed.
     *
     * @param ordinal its place among the timelines of the script
     * @param headerHash short hash of its first line
     */
    public record FoldedBlockKey(int ordinal, String headerHash) {}
}
