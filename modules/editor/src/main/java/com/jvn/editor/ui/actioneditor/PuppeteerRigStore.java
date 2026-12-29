package com.jvn.editor.ui.actioneditor;

import com.jvn.core.io.PropertiesFiles;
import com.jvn.core.text.TextValues;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Persists reusable Puppeteer rig structure to
 * {@code <projectRoot>/config/puppeteer/rig.properties}.
 *
 * <p>This store is intentionally structural: it saves group hierarchy, track
 * membership/presentation state, and layer-link constraints. Timeline
 * keyframes stay in JES exports/drafts so shot animation does not leak into
 * every new scene launch.
 */
public final class PuppeteerRigStore {
    private static final Logger log = LoggerFactory.getLogger(PuppeteerRigStore.class);

    /** Name of the file in the project's {@code config/puppeteer} folder. */
    static final String FILENAME = "rig.properties";
    private static final int SUPPORTED_VERSION = 1;
    /** Most entries of one kind that are read, so that a damaged count can't make loading endless. */
    private static final int MAX_STORED_ENTRY_COUNT = 10_000;
    /** Largest file that is read. */
    private static final long MAX_RIG_FILE_BYTES = 4L * 1024L * 1024L;

    private PuppeteerRigStore() {}

    public static void save(File projectRoot, AnimationProject project) {
        if (projectRoot == null || project == null) return;
        List<EntityGroup> groups = sortedGroups(project);
        Map<String, Constraint> constraints = project.getConstraintsView();
        Properties stored;
        try {
            stored = readStored(resolveFile(projectRoot).toPath());
        } catch (NoSuchFileException missing) {
            stored = new Properties();
        } catch (IOException e) {
            // The file may have changed since opening. Never treat a failed merge as an empty rig.
            log.warn("Leaving unreadable Puppeteer rigs unchanged: {}", e.toString());
            return;
        }
        List<String> otherTracks = tracksOfOtherScenes(stored, project);
        List<String> otherConstraints = constraintsOfOtherScenes(stored, project);
        if (groups.isEmpty() && constraints.isEmpty() && otherTracks.isEmpty() && otherConstraints.isEmpty()) {
            deleteFile(projectRoot);
            return;
        }

        Properties props = new Properties();
        props.setProperty("rig.version", "1");

        int groupIndex = 0;
        for (EntityGroup group : groups) {
            if (group == null || isBlank(group.getName())) continue;
            String pfx = "group." + groupIndex;
            props.setProperty(pfx + ".name", group.getName());
            props.setProperty(pfx + ".parent", safe(group.getParentGroupName()));
            props.setProperty(pfx + ".layer", Integer.toString(group.getLayerOrder()));
            props.setProperty(pfx + ".expanded", Boolean.toString(group.isExpanded()));
            props.setProperty(pfx + ".locked", Boolean.toString(group.isLocked()));
            groupIndex++;
        }
        for (String pfx : groupsNeededBy(stored, otherTracks, project)) {
            copyEntry(stored, pfx, props, "group." + groupIndex++);
        }
        props.setProperty("group.count", Integer.toString(groupIndex));

        int trackIndex = 0;
        for (EntityTrack track : project.getTracks()) {
            if (track == null || isBlank(track.getEntityName())) continue;
            if (!track.hasParent() && track.isVisible() && track.isExpanded()
                    && !track.isLocked() && track.getLayerOrder() == 0) {
                continue;
            }
            String pfx = "track." + trackIndex;
            props.setProperty(pfx + ".name", track.getEntityName());
            props.setProperty(pfx + ".parent", safe(track.getParentGroupName()));
            props.setProperty(pfx + ".visible", Boolean.toString(track.isVisible()));
            props.setProperty(pfx + ".expanded", Boolean.toString(track.isExpanded()));
            props.setProperty(pfx + ".locked", Boolean.toString(track.isLocked()));
            props.setProperty(pfx + ".layer", Integer.toString(track.getLayerOrder()));
            trackIndex++;
        }
        for (String pfx : otherTracks) copyEntry(stored, pfx, props, "track." + trackIndex++);
        props.setProperty("track.count", Integer.toString(trackIndex));

        int constraintIndex = 0;
        for (Map.Entry<String, Constraint> entry : constraints.entrySet()) {
            String target = entry.getKey();
            Constraint constraint = entry.getValue();
            if (isBlank(target) || constraint == null || constraint.getType() == null
                    || isBlank(constraint.getTargetEntityName())) {
                continue;
            }
            String pfx = "constraint." + constraintIndex;
            props.setProperty(pfx + ".target", target);
            props.setProperty(pfx + ".type", constraint.getType().name());
            props.setProperty(pfx + ".source", constraint.getTargetEntityName());
            props.setProperty(pfx + ".offsetX", Double.toString(constraint.getOffsetX()));
            props.setProperty(pfx + ".offsetY", Double.toString(constraint.getOffsetY()));
            props.setProperty(pfx + ".inheritRot", Boolean.toString(constraint.isInheritRotation()));
            props.setProperty(pfx + ".inheritScale", Boolean.toString(constraint.isInheritScale()));
            constraintIndex++;
        }
        for (String pfx : otherConstraints) copyEntry(stored, pfx, props, "constraint." + constraintIndex++);
        props.setProperty("constraint.count", Integer.toString(constraintIndex));

        try {
            Path dir = projectRoot.toPath().resolve("config").resolve("puppeteer");
            PropertiesFiles.store(dir.resolve(FILENAME), props, "Puppeteer reusable rig structure");
        } catch (IOException e) {
            log.warn("Could not save Puppeteer rigs: {}", e.toString());
        }
    }

    public static void load(File projectRoot, AnimationProject project) {
        if (projectRoot == null || project == null) return;
        File file = resolveFile(projectRoot);
        if (file == null || !file.isFile()) return;

        Path filePath = file.toPath();
        Properties props;
        try {
            props = readStored(filePath);
        } catch (IOException e) {
            log.warn("Could not read Puppeteer rigs: {}", e.toString());
            PropertiesFiles.keepUnreadableCopy(filePath);
            return;
        }

        int groupCount = parseEntryCount(props, "group.count");
        Map<String, String> groupParents = new LinkedHashMap<>();
        for (int i = 0; i < groupCount; i++) {
            String pfx = "group." + i;
            String name = props.getProperty(pfx + ".name", "").trim();
            if (name.isEmpty()) continue;
            groupParents.put(name, props.getProperty(pfx + ".parent", "").trim());
        }

        int trackCount = parseEntryCount(props, "track.count");
        Set<String> groupsToRestore = new LinkedHashSet<>();
        for (int i = 0; i < trackCount; i++) {
            String pfx = "track." + i;
            String name = props.getProperty(pfx + ".name", "").trim();
            if (name.isEmpty() || project.getTrack(name) == null) continue;
            includeGroupAncestors(
                props.getProperty(pfx + ".parent", "").trim(),
                groupParents,
                groupsToRestore);
        }

        project.clearGroups();
        project.clearConstraints();

        for (int i = 0; i < groupCount; i++) {
            String pfx = "group." + i;
            String name = props.getProperty(pfx + ".name", "").trim();
            if (name.isEmpty() || !groupsToRestore.contains(name)) continue;
            EntityGroup group = project.getOrCreateGroup(name);
            group.setLayerOrder(parseInt(props.getProperty(pfx + ".layer"), 0));
            group.setExpanded(parseBoolean(props.getProperty(pfx + ".expanded"), true));
            group.setLocked(parseBoolean(props.getProperty(pfx + ".locked"), false));
        }
        for (int i = 0; i < groupCount; i++) {
            String pfx = "group." + i;
            String name = props.getProperty(pfx + ".name", "").trim();
            String parent = props.getProperty(pfx + ".parent", "").trim();
            if (name.isEmpty() || parent.isEmpty()
                    || !groupsToRestore.contains(name)
                    || !groupsToRestore.contains(parent)) continue;
            project.getOrCreateGroup(parent);
            project.addGroupToGroup(name, parent);
        }

        for (int i = 0; i < trackCount; i++) {
            String pfx = "track." + i;
            String name = props.getProperty(pfx + ".name", "").trim();
            EntityTrack track = name.isEmpty() ? null : project.getTrack(name);
            if (track == null) continue;
            track.setVisible(parseBoolean(props.getProperty(pfx + ".visible"), true));
            track.setExpanded(parseBoolean(props.getProperty(pfx + ".expanded"), true));
            track.setLocked(parseBoolean(props.getProperty(pfx + ".locked"), false));
            track.setLayerOrder(parseInt(props.getProperty(pfx + ".layer"), 0));
            String parent = props.getProperty(pfx + ".parent", "").trim();
            if (!parent.isEmpty() && groupsToRestore.contains(parent)) {
                project.getOrCreateGroup(parent);
                project.addEntityToGroup(name, parent);
            }
        }

        int constraintCount = parseEntryCount(props, "constraint.count");
        for (int i = 0; i < constraintCount; i++) {
            String pfx = "constraint." + i;
            String target = props.getProperty(pfx + ".target", "").trim();
            String source = props.getProperty(pfx + ".source", "").trim();
            Constraint.Type type = parseConstraintType(props.getProperty(pfx + ".type"));
            if (target.isEmpty() || source.isEmpty() || type == null
                    || project.getTrack(target) == null
                    || project.getTrack(source) == null) continue;
            Constraint constraint = new Constraint(
                type,
                source,
                TextValues.parseFiniteDouble(props.getProperty(pfx + ".offsetX"), 0.0),
                TextValues.parseFiniteDouble(props.getProperty(pfx + ".offsetY"), 0.0),
                parseBoolean(props.getProperty(pfx + ".inheritRot"), true),
                parseBoolean(props.getProperty(pfx + ".inheritScale"), true)
            );
            project.setConstraint(target, constraint);
        }
    }

    /**
     * Reads the saved rig. Loading and merging both use this, so that they accept the same file sizes and
     * format versions.
     *
     * @throws IOException if the file is missing, too large, unreadable or has another version
     */
    private static Properties readStored(Path file) throws IOException {
        if (Files.size(file) > MAX_RIG_FILE_BYTES) throw new IOException("File is too large");
        Properties props = PropertiesFiles.load(file);
        String version = props.getProperty("rig.version");
        if (parseInt(version, -1) != SUPPORTED_VERSION) throw new IOException("Unsupported rig version " + version);
        return props;
    }

    /**
     * Returns the entries of saved tracks that the project doesn't have, such as {@code track.3}. They belong
     * to other scenes and must stay in the file.
     */
    private static List<String> tracksOfOtherScenes(Properties stored, AnimationProject project) {
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < parseEntryCount(stored, "track.count"); i++) {
            String name = stored.getProperty("track." + i + ".name", "").trim();
            if (!name.isEmpty() && project.getTrack(name) == null) entries.add("track." + i);
        }
        return entries;
    }

    /**
     * Returns the entries of saved links that belong to other scenes, because the project lacks one of the two
     * entities. A link whose target has a new one in the project is left out.
     */
    private static List<String> constraintsOfOtherScenes(Properties stored, AnimationProject project) {
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < parseEntryCount(stored, "constraint.count"); i++) {
            String target = stored.getProperty("constraint." + i + ".target", "").trim();
            String source = stored.getProperty("constraint." + i + ".source", "").trim();
            if (target.isEmpty() || source.isEmpty() || project.getConstraint(target) != null) continue;
            if (project.getTrack(target) == null || project.getTrack(source) == null) {
                entries.add("constraint." + i);
            }
        }
        return entries;
    }

    /**
     * Returns the entries of the saved groups that contain the given tracks, directly or through other groups.
     * Groups that the project has are left out, because it saves them itself.
     */
    private static List<String> groupsNeededBy(Properties stored, List<String> tracks, AnimationProject project) {
        Map<String, String> entries = new LinkedHashMap<>();
        Map<String, String> parents = new LinkedHashMap<>();
        for (int i = 0; i < parseEntryCount(stored, "group.count"); i++) {
            String name = stored.getProperty("group." + i + ".name", "").trim();
            if (name.isEmpty()) continue;
            entries.put(name, "group." + i);
            parents.put(name, stored.getProperty("group." + i + ".parent", "").trim());
        }
        Set<String> needed = new LinkedHashSet<>();
        for (String track : tracks) {
            includeGroupAncestors(stored.getProperty(track + ".parent", "").trim(), parents, needed);
        }
        List<String> result = new ArrayList<>();
        for (String name : needed) {
            if (project.getGroup(name) == null) result.add(entries.get(name));
        }
        return result;
    }

    /**
     * Copies all values of an entry and gives it another number.
     *
     * @param fromPrefix the entry in {@code from}, such as {@code group.2}
     * @param toPrefix the entry in {@code to}
     */
    private static void copyEntry(Properties from, String fromPrefix, Properties to, String toPrefix) {
        for (String key : from.stringPropertyNames()) {
            if (key.startsWith(fromPrefix + ".")) {
                to.setProperty(toPrefix + key.substring(fromPrefix.length()), from.getProperty(key));
            }
        }
    }

    /**
     * Adds a group and all groups around it to a set. It stops at a group that isn't saved or is already in the
     * set, so groups that contain each other can't make it loop.
     *
     * @param groupParents the group around each saved group, by name; blank for none
     */
    private static void includeGroupAncestors(
            String groupName,
            Map<String, String> groupParents,
            Set<String> groupsToRestore) {
        String current = groupName;
        while (!isBlank(current)
                && groupParents.containsKey(current)
                && groupsToRestore.add(current)) {
            current = groupParents.get(current);
        }
    }

    /**
     * Reads a number of entries, limited to 0 to {@value #MAX_STORED_ENTRY_COUNT}. Missing or invalid numbers
     * count as 0.
     */
    private static int parseEntryCount(Properties props, String key) {
        int count = parseInt(props == null ? null : props.getProperty(key), 0);
        return Math.max(0, Math.min(MAX_STORED_ENTRY_COUNT, count));
    }

    /** Returns the project's groups by name, so that the file doesn't change if only their order does. */
    private static List<EntityGroup> sortedGroups(AnimationProject project) {
        List<EntityGroup> groups = new ArrayList<>();
        for (EntityGroup group : project.getGroups()) {
            if (group != null) groups.add(group);
        }
        groups.sort(Comparator.comparing(EntityGroup::getName, String.CASE_INSENSITIVE_ORDER));
        return groups;
    }

    /** Deletes the rig file, if there is one. Failures are ignored. */
    private static void deleteFile(File projectRoot) {
        try {
            File file = resolveFile(projectRoot);
            if (file != null && file.isFile()) file.delete();
        } catch (Exception ignored) {
            // non-critical cleanup
        }
    }

    /** Returns the project's rig file, which may not exist, or {@code null} without a project. */
    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config")
            .resolve("puppeteer")
            .resolve(FILENAME)
            .toFile();
    }

    /** Returns the type of a saved link, or {@code null} if it is missing or unknown. Case is ignored. */
    static Constraint.Type parseConstraintType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Constraint.Type.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Parses a whole number, or returns the fallback if it is missing or invalid. */
    private static int parseInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    /** Parses a boolean, also written as 1, 0, yes or no. The fallback is used for everything else. */
    private static boolean parseBoolean(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized)) return true;
        if ("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized)) return false;
        return fallback;
    }

    /** Returns whether a text is {@code null} or blank. */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Returns the text, or an empty one for {@code null}. */
    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
