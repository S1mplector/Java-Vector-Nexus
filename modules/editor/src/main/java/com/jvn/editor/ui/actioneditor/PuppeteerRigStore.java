package com.jvn.editor.ui.actioneditor;

import com.jvn.core.io.PropertiesFiles;
import com.jvn.core.text.TextValues;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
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

    static final String FILENAME = "rig.properties";
    private static final int SUPPORTED_VERSION = 1;
    private static final int MAX_STORED_ENTRY_COUNT = 10_000;
    private static final long MAX_RIG_FILE_BYTES = 4L * 1024L * 1024L;

    private PuppeteerRigStore() {}

    public static void save(File projectRoot, AnimationProject project) {
        if (projectRoot == null || project == null) return;
        List<EntityGroup> groups = sortedGroups(project);
        Map<String, Constraint> constraints = project.getConstraintsView();
        Properties stored = readStored(projectRoot);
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
            if (Files.size(filePath) > MAX_RIG_FILE_BYTES) throw new IOException("File is too large");
            props = PropertiesFiles.load(filePath);
            String version = props.getProperty("rig.version");
            if (parseInt(version, -1) != SUPPORTED_VERSION) throw new IOException("Unsupported rig version " + version);
        } catch (IOException e) {
            log.warn("Could not read Puppeteer rigs: {}", e.toString());
            // Closing Puppeteer saves over or deletes this file.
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

    /** The saved rigs, or no entries if there are none that can be read. {@link #load} reports problems. */
    private static Properties readStored(File projectRoot) {
        Path file = resolveFile(projectRoot).toPath();
        try {
            if (Files.isRegularFile(file) && Files.size(file) <= MAX_RIG_FILE_BYTES) {
                Properties props = PropertiesFiles.load(file);
                if (parseInt(props.getProperty("rig.version"), -1) == SUPPORTED_VERSION) return props;
            }
        } catch (IOException e) {
            log.warn("Could not read the saved Puppeteer rigs of other scenes: {}", e.toString());
        }
        return new Properties();
    }

    /** Saved tracks that the project doesn't have: they belong to other scenes and must stay in the file. */
    private static List<String> tracksOfOtherScenes(Properties stored, AnimationProject project) {
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < parseEntryCount(stored, "track.count"); i++) {
            String name = stored.getProperty("track." + i + ".name", "").trim();
            if (!name.isEmpty() && project.getTrack(name) == null) entries.add("track." + i);
        }
        return entries;
    }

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

    private static void copyEntry(Properties from, String fromPrefix, Properties to, String toPrefix) {
        for (String key : from.stringPropertyNames()) {
            if (key.startsWith(fromPrefix + ".")) {
                to.setProperty(toPrefix + key.substring(fromPrefix.length()), from.getProperty(key));
            }
        }
    }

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

    private static int parseEntryCount(Properties props, String key) {
        int count = parseInt(props == null ? null : props.getProperty(key), 0);
        return Math.max(0, Math.min(MAX_STORED_ENTRY_COUNT, count));
    }

    private static List<EntityGroup> sortedGroups(AnimationProject project) {
        List<EntityGroup> groups = new ArrayList<>();
        for (EntityGroup group : project.getGroups()) {
            if (group != null) groups.add(group);
        }
        groups.sort(Comparator.comparing(EntityGroup::getName, String.CASE_INSENSITIVE_ORDER));
        return groups;
    }

    private static void deleteFile(File projectRoot) {
        try {
            File file = resolveFile(projectRoot);
            if (file != null && file.isFile()) file.delete();
        } catch (Exception ignored) {
            // non-critical cleanup
        }
    }

    private static File resolveFile(File projectRoot) {
        if (projectRoot == null) return null;
        return projectRoot.toPath()
            .resolve("config")
            .resolve("puppeteer")
            .resolve(FILENAME)
            .toFile();
    }

    static Constraint.Type parseConstraintType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Constraint.Type.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static int parseInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static boolean parseBoolean(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized)) return true;
        if ("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized)) return false;
        return fallback;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
