package com.jvn.editor.ui.actioneditor;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.jvn.core.animation.TimelineDataDiagnostics;
import com.jvn.core.vn.LayerTargetNaming;
import com.jvn.core.vn.VnCharacter;

/**
 * Checks a timeline before its code is exported or it is registered for the game. It adds checks that need the
 * project, such as whether files exist, to those of {@link TimelineDiagnostic}. Findings of severity
 * {@code ERROR} block the action; the user may accept warnings. {@link PuppeteerExportReviewDialogs} shows
 * them.
 *
 * <p>The class only reads the project and has no state. The names of timelines are checked separately with
 * {@link #validateTimelineName}, because a name is only needed for saving and registering.
 */
final class PuppeteerVerification {
    /** Longest allowed timeline name in characters. */
    private static final int MAX_TIMELINE_NAME_LENGTH = 96;
    /** Suggestion shown with every finding about unsuitable characters in a name. */
    private static final String TIMELINE_NAME_RULES =
        "Use letters, numbers, underscores, dashes, or dots. Do not use spaces, slashes, '..', or reserved device names.";
    /**
     * Names that Windows reserves for devices, in lower case. A file can't have such a name, with or without an
     * extension.
     */
    private static final Set<String> RESERVED_FILE_NAMES = Set.of(
        "con", "prn", "aux", "nul",
        "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
        "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9"
    );

    /** What the user is about to do with the timeline. */
    enum Mode {
        /** Generate the code, to copy or insert it. Only the general checks run. */
        EXPORT_CODE,
        /**
         * Make the timeline available to the game under its name. The checks for baked groups, camera tracks
         * and the resulting timeline data run too.
         */
        REGISTER_RUNTIME
    }

    private PuppeteerVerification() {
    }

    /**
     * Does the same as {@link #diagnose(AnimationProject, Set, File, Mode, VnCharacter, String)} without
     * checking the layers of a character.
     */
    static List<TimelineDiagnostic.Message> diagnose(
        AnimationProject project,
        Set<String> knownEntities,
        File projectRoot,
        Mode mode
    ) {
        return diagnose(project, knownEntities, projectRoot, mode, null, null);
    }

    /**
     * Runs all checks and returns what they found, in the order of the checks and not sorted by severity.
     *
     * @param project timeline to check; {@code null} gives an empty list
     * @param knownEntities names of the entities in the scene, or {@code null} if they aren't known
     * @param projectRoot folder to which relative asset paths belong, or {@code null}
     * @param mode decides whether the checks for registering are included
     * @param character character whose layers the tracks may belong to, or {@code null} to skip the check of
     *     layers
     * @param characterId id of the character in the story; blank or {@code null} also skips the check of layers
     * @return an unmodifiable list, empty if nothing was found
     */
    static List<TimelineDiagnostic.Message> diagnose(
        AnimationProject project,
        Set<String> knownEntities,
        File projectRoot,
        Mode mode,
        VnCharacter character,
        String characterId
    ) {
        if (project == null) {
            return Collections.emptyList();
        }

        List<TimelineDiagnostic.Message> messages = new ArrayList<>(
            TimelineDiagnostic.diagnose(project, knownEntities)
        );

        diagnoseContent(project, messages);
        diagnoseAudioFiles(project, projectRoot, messages);
        diagnoseSceneEntityAssets(project, projectRoot, messages);
        diagnoseOrbitPivotRisk(project, messages);
        diagnoseUnresolvedLayerProxies(project, character, characterId, knownEntities, messages);

        if (mode == Mode.REGISTER_RUNTIME) {
            diagnoseRuntimeRegistration(project, messages);
            diagnoseRuntimeData(project, messages);
        }

        return Collections.unmodifiableList(messages);
    }

    /**
     * Checks whether a name can be used for a timeline. The name becomes a file name and is written in story
     * scripts, so it must start with a letter or digit, contain only letters, digits, {@code _}, {@code -} and
     * {@code .}, have at most 96 characters and no {@code ..}, and not be a device name of Windows such as
     * {@code con} or {@code con.old}.
     *
     * <p>All problems are listed, not just the first. Only a blank name gives a single finding.
     *
     * @param rawName the name; spaces around it are ignored
     * @return an unmodifiable list of errors, empty if the name is fine
     */
    static List<TimelineDiagnostic.Message> validateTimelineName(String rawName) {
        List<TimelineDiagnostic.Message> messages = new ArrayList<>();
        String name = rawName == null ? "" : rawName.trim();
        if (name.isBlank()) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                "(timeline)",
                "Timeline name is empty",
                "Set a name such as hero_entrance before registering"
            ));
            return Collections.unmodifiableList(messages);
        }
        if (name.length() > MAX_TIMELINE_NAME_LENGTH) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                name,
                "Timeline name is too long (" + name.length() + " characters)",
                "Keep timeline names under " + MAX_TIMELINE_NAME_LENGTH + " characters"
            ));
        }
        if (".".equals(name) || "..".equals(name) || name.contains("..")) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                name,
                "Timeline name cannot contain '..'",
                TIMELINE_NAME_RULES
            ));
        }
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                name,
                "Timeline name cannot contain path separators",
                TIMELINE_NAME_RULES
            ));
        }
        if (!name.matches("[A-Za-z0-9][A-Za-z0-9_.-]*")) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                name,
                "Timeline name contains characters that are unsafe for JES files or VNS calls",
                TIMELINE_NAME_RULES
            ));
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        int dot = lower.indexOf('.');
        String base = dot >= 0 ? lower.substring(0, dot) : lower;
        if (RESERVED_FILE_NAMES.contains(base)) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.ERROR,
                name,
                "Timeline name uses a reserved filename on some operating systems",
                "Rename it to something project-specific, such as " + name + "_timeline"
            ));
        }
        return Collections.unmodifiableList(messages);
    }

    /** Returns whether {@link #validateTimelineName} finds nothing wrong with a name. */
    static boolean isValidTimelineName(String rawName) {
        return validateTimelineName(rawName).stream()
            .noneMatch(message -> message.severity() == TimelineDiagnostic.Severity.ERROR);
    }

    /**
     * Warns if the timeline has no tracks, groups, audio cues or event cues at all. A track without keyframes
     * counts as content here.
     */
    private static void diagnoseContent(AnimationProject project, List<TimelineDiagnostic.Message> messages) {
        boolean hasTracks = project.getTracks().iterator().hasNext();
        boolean hasGroups = project.getGroups().iterator().hasNext();
        boolean hasAudio = !project.getAudioCues().isEmpty();
        boolean hasEvents = !project.getEditorEventCues().isEmpty();
        if (!hasTracks && !hasGroups && !hasAudio && !hasEvents) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                "(timeline)",
                "Timeline is empty and will export/register as a no-op",
                "Add keyframes, audio cues, or event cues before exporting"
            ));
        }
    }

    /**
     * Reports audio cues whose file is missing, as errors, and cues with an absolute path, as warnings, because
     * that path won't exist on a player's computer. A cue without a file is left to the other checks.
     */
    private static void diagnoseAudioFiles(
        AnimationProject project,
        File projectRoot,
        List<TimelineDiagnostic.Message> messages
    ) {
        for (AudioCue cue : project.getAudioCues()) {
            if (cue == null) continue;
            String path = cue.getAudioFile() == null ? "" : cue.getAudioFile().trim();
            if (path.isBlank()) continue;
            if (isAbsolutePath(path)) {
                messages.add(new TimelineDiagnostic.Message(
                    TimelineDiagnostic.Severity.WARNING,
                    "(audio)",
                    "Audio cue file '" + path + "' uses an absolute path and may not work in packaged builds",
                    "Import the file into the project and reference it with a relative path"
                ));
            }
            Path resolved = resolveProjectPath(projectRoot, path);
            if (resolved == null || !Files.isRegularFile(resolved)) {
                messages.add(new TimelineDiagnostic.Message(
                    TimelineDiagnostic.Severity.ERROR,
                    "(audio)",
                    "Audio cue file '" + path + "' does not exist on disk",
                    projectRoot != null && projectRoot.isDirectory()
                        ? "Import the file into the project or fix the relative path"
                        : "Open the project root or use an absolute file path"
                ));
            }
        }
    }

    /**
     * Reports missing images and absolute paths of the entities stored with the project. The image path of an
     * entity can name several layers, separated by {@code |}; each is checked.
     */
    private static void diagnoseSceneEntityAssets(
        AnimationProject project,
        File projectRoot,
        List<TimelineDiagnostic.Message> messages
    ) {
        for (AnimationProject.SceneEntitySnapshot snapshot : project.getSceneEntitySnapshotsView().values()) {
            if (snapshot == null) continue;
            String imagePath = snapshot.imagePath() == null ? "" : snapshot.imagePath().trim();
            if (imagePath.isBlank()) continue;
            for (String part : imagePath.split("\\|")) {
                String path = part == null ? "" : part.trim();
                if (path.isBlank()) continue;
                if (isAbsolutePath(path)) {
                    messages.add(new TimelineDiagnostic.Message(
                        TimelineDiagnostic.Severity.WARNING,
                        snapshot.name().isBlank() ? "(scene)" : snapshot.name(),
                        "Scene asset '" + path + "' uses an absolute path and may not work in packaged builds",
                        "Import the asset into the project and reference it with a relative path"
                    ));
                }
                Path resolved = resolveProjectPath(projectRoot, path);
                if (resolved == null || !Files.isRegularFile(resolved)) {
                    messages.add(new TimelineDiagnostic.Message(
                        TimelineDiagnostic.Severity.ERROR,
                        snapshot.name().isBlank() ? "(scene)" : snapshot.name(),
                        "Scene asset '" + path + "' does not exist on disk",
                        projectRoot != null && projectRoot.isDirectory()
                            ? "Relink the entity image or import the missing asset into the project"
                            : "Open the project root so Puppeteer can resolve relative asset paths"
                    ));
                }
            }
        }
    }

    /** Part of the description of every warning about a rotation that loses its pivot. */
    static final String ORBIT_PIVOT_RISK_MARKER = "orbit pivot may not export/reload correctly";

    /**
     * Warns about each entity whose rotation would be exported without its pivot. The text names the cause,
     * because the solution differs: there is no pivot at all, the pivot is taken from another entity that has
     * none, or the picture that the pivot refers to isn't known.
     */
    private static void diagnoseOrbitPivotRisk(
        AnimationProject project,
        List<TimelineDiagnostic.Message> messages
    ) {
        for (EntityTrack track : project.getTracks()) {
            if (track == null) continue;
            String entity = track.getEntityName();
            if (!project.isOrbitPivotAtRisk(entity)) continue;

            String sourceEntity = project.getOrbitAnchorSourcesView().get(entity);
            String reason;
            String quickFix;
            if (!project.hasOrbitAnchor(entity) && (sourceEntity == null || sourceEntity.isBlank())) {
                reason = "has rotation keyframes but no orbit anchor";
                quickFix = "Place an anchor and click \"Set Pivot\" in the Anchors panel, or remove the rotation keyframes";
            } else if (sourceEntity != null && !sourceEntity.isBlank()) {
                reason = "has a pivot sourced from \"" + sourceEntity + "\", which has no resolvable anchor or scene snapshot";
                quickFix = "Give \"" + sourceEntity + "\" its own orbit anchor, or set a direct anchor on \"" + entity + "\"";
            } else {
                reason = "has an orbit anchor but no valid scene snapshot to pivot around";
                quickFix = "Reselect the entity in the scene so Puppeteer can capture its current snapshot, then re-place the anchor";
            }

            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                entity,
                "\"" + entity + "\" " + reason + " — " + ORBIT_PIVOT_RISK_MARKER
                    + "; rotation will export as a plain positional move instead of pivoting",
                quickFix
            ));
        }
    }

    /**
     * Returns a warning for each entity whose rotation would be exported as a plain move, worded for the review before
     * code is generated. {@link #diagnose} reports the same entities with the cause of each problem.
     */
    static List<TimelineDiagnostic.Message> orbitPivotExportWarnings(AnimationProject project) {
        List<TimelineDiagnostic.Message> warnings = new ArrayList<>();
        for (EntityTrack track : project.getTracks()) {
            if (track == null) continue;
            String entity = track.getEntityName();
            if (!project.isOrbitPivotAtRisk(entity)) continue;
            warnings.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                entity,
                "\"" + entity + "\" " + ORBIT_PIVOT_RISK_MARKER
                    + "; rotation will export as a plain positional move instead of pivoting",
                "Open the orbit-pivot warning badge on this entity's track for details"
            ));
        }
        return warnings;
    }

    /** Part of the description of every warning about a character layer that the game would not find. */
    static final String UNRESOLVED_LAYER_PROXY_MARKER = "does not resolve to a runtime proxy";

    /**
     * Warns about tracks that are named like a layer or layer group of the character but match no entity of the
     * scene under any of the names that {@link LayerTargetNaming} gives the layer. Such keyframes would move
     * nothing in the game. Tracks without keyframes are ignored. The names of groups are tried for
     * {@code neutral} and every declared expression.
     *
     * <p>Nothing is checked if the character or the names in the scene aren't known.
     */
    private static void diagnoseUnresolvedLayerProxies(
        AnimationProject project,
        VnCharacter character,
        String characterId,
        Set<String> knownEntities,
        List<TimelineDiagnostic.Message> messages
    ) {
        if (character == null || characterId == null || characterId.isBlank()) return;
        if (knownEntities == null || knownEntities.isEmpty()) return;
        Set<String> known = knownEntities;

        for (EntityTrack track : project.getTracks()) {
            if (track == null) continue;
            String layerId = track.getEntityName();
            if (layerId == null || layerId.isBlank()) continue;
            List<VnCharacter.LayerGroup> groupChain = character.getLayerGroupChainForLayer(layerId);
            if (!character.getLayerIds().contains(layerId) && groupChain.isEmpty()) continue;

            int keyframeCount = trackKeyframeCount(track);
            if (keyframeCount == 0) continue;

            List<String> candidates = new ArrayList<>(
                LayerTargetNaming.declaredLayerTargetNames(character, characterId, null, layerId)
            );
            for (VnCharacter.LayerGroup group : groupChain) {
                candidates.addAll(LayerTargetNaming.groupTargetNames(characterId, "neutral", group.id()));
                for (String declaredExpression : character.getExpressionLayerIdsByName().keySet()) {
                    candidates.addAll(
                        LayerTargetNaming.groupTargetNames(characterId, declaredExpression, group.id())
                    );
                }
            }
            if (candidates.stream().anyMatch(known::contains)) continue;

            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                layerId,
                "Layer '" + layerId + "' has " + keyframeCount + " keyframes but "
                    + UNRESOLVED_LAYER_PROXY_MARKER,
                "Check that '" + layerId + "' is included in this expression's layer id list "
                    + "(@charlayer/expressionLayerIds), and that the Puppeteer rig "
                    + "(config/puppeteer/rig.properties) matches the current track naming. "
                    + "This check compares against the current editor scene's entities, which may not "
                    + "exactly match what the running game actually animates — verify in a live preview if unsure."
            ));
        }
    }

    /** Returns the number of keyframes in a track, those of custom properties included. */
    private static int trackKeyframeCount(EntityTrack track) {
        int count = 0;
        for (PropertyType property : PropertyType.values()) {
            count += track.getKeyframes(property).size();
        }
        for (String key : track.getAnimatedCustomProperties()) {
            count += track.getCustomKeyframes(key).size();
        }
        return count;
    }

    private static void diagnoseRuntimeRegistration(
        AnimationProject project,
        List<TimelineDiagnostic.Message> messages
    ) {
        for (EntityGroup group : project.getGroups()) {
            if (group == null) continue;
            EntityTrack groupTrack = group.getGroupTrack();
            if (!isAnimated(groupTrack)) continue;
            List<String> childEntities = project.collectGroupEntityNames(group.getName());
            if (childEntities.isEmpty()) {
                messages.add(new TimelineDiagnostic.Message(
                    TimelineDiagnostic.Severity.WARNING,
                    group.getName(),
                    "Animated group '" + group.getName() + "' has no child entities and will not affect runtime playback",
                    "Add entities to the group or remove the group animation"
                ));
                continue;
            }
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.INFO,
                group.getName(),
                "Animated group '" + group.getName() + "' will be baked into "
                    + childEntities.size() + " child entity track(s) during runtime registration",
                "Use Runtime Data Preview in Puppeteer to inspect the registered result"
            ));
        }

        int cameraCarrierCount = 0;
        String mixedCameraTrack = null;

        for (EntityTrack track : project.getTracks()) {
            if (track == null) continue;
            boolean hasCameraKeys = track.hasKeyframes(PropertyType.CAMERA_X)
                || track.hasKeyframes(PropertyType.CAMERA_Y)
                || track.hasKeyframes(PropertyType.CAMERA_ZOOM);
            if (!hasCameraKeys) continue;
            cameraCarrierCount++;

            boolean hasEntityKeys = track.hasKeyframes(PropertyType.X)
                || track.hasKeyframes(PropertyType.Y)
                || track.hasKeyframes(PropertyType.Z)
                || track.hasKeyframes(PropertyType.PIVOT_X)
                || track.hasKeyframes(PropertyType.PIVOT_Y)
                || track.hasKeyframes(PropertyType.ROTATION)
                || track.hasKeyframes(PropertyType.SCALE_X)
                || track.hasKeyframes(PropertyType.SCALE_Y)
                || track.hasKeyframes(PropertyType.MIRROR_X)
                || track.hasKeyframes(PropertyType.ALPHA)
                || track.hasKeyframes(PropertyType.VISIBILITY);
            if (hasEntityKeys && mixedCameraTrack == null) {
                mixedCameraTrack = track.getEntityName();
            }
        }

        if (cameraCarrierCount > 1) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                "__camera__",
                "Camera keyframes are spread across multiple tracks; runtime registration will apply all of them in track order",
                "Keep camera animation on the dedicated runtime camera lane"
            ));
        }
        if (mixedCameraTrack != null
            && !TimelinePanel.RUNTIME_CAMERA_TARGET.equalsIgnoreCase(mixedCameraTrack)) {
            messages.add(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.WARNING,
                mixedCameraTrack,
                "Camera keyframes are mixed into entity track '" + mixedCameraTrack + "'",
                "Move camera animation to the dedicated runtime camera lane"
            ));
        }
    }

    /**
     * Checks the data that would be registered, with groups already applied to their members, and adds what
     * {@link #diagnose} hasn't reported yet.
     */
    private static void diagnoseRuntimeData(
        AnimationProject project,
        List<TimelineDiagnostic.Message> messages
    ) {
        for (TimelineDataDiagnostics.Message message :
            TimelineDataDiagnostics.diagnose(project.toTimelineData(project.getName()))) {
            addIfAbsent(messages, new TimelineDiagnostic.Message(
                mapSeverity(message.severity()),
                message.target(),
                message.description(),
                message.quickFix()
            ));
        }
    }

    /**
     * Returns the file that a path means. An absolute path is used as it is and a relative one belongs to the
     * project. Without a project folder, it is relative to the folder in which the editor runs.
     *
     * @return the file, which need not exist, or {@code null} for a blank path
     */
    private static Path resolveProjectPath(File projectRoot, String rawPath) {
        String path = rawPath == null ? "" : rawPath.trim();
        if (path.isBlank()) return null;

        Path direct = Path.of(path);
        if (direct.isAbsolute()) {
            return direct.normalize();
        }
        if (projectRoot != null && projectRoot.isDirectory()) {
            return projectRoot.toPath().resolve(path.replace('\\', '/')).normalize();
        }
        return direct.normalize();
    }

    /** Returns whether a path is absolute by the rules of this computer. {@code C:/x} is not absolute on Linux. */
    private static boolean isAbsolutePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return false;
        return Path.of(rawPath.trim()).isAbsolute();
    }

    /**
     * Returns whether a track has a keyframe in any property, custom ones included. {@code null} counts as not
     * animated.
     */
    private static boolean isAnimated(EntityTrack track) {
        if (track == null) return false;
        for (PropertyType property : PropertyType.values()) {
            if (track.hasKeyframes(property)) return true;
        }
        for (String key : track.getAnimatedCustomProperties()) {
            if (track.hasCustomKeyframes(key)) return true;
        }
        return false;
    }

    /** Translates the severity used by the checks of timeline data. {@code null} counts as {@code INFO}. */
    private static TimelineDiagnostic.Severity mapSeverity(TimelineDataDiagnostics.Severity severity) {
        if (severity == null) return TimelineDiagnostic.Severity.INFO;
        return switch (severity) {
            case ERROR -> TimelineDiagnostic.Severity.ERROR;
            case WARNING -> TimelineDiagnostic.Severity.WARNING;
            case INFO -> TimelineDiagnostic.Severity.INFO;
        };
    }

    /**
     * Adds a finding unless the list has one with the same severity, target and description. Two suggestions
     * for the same problem aren't kept.
     */
    private static void addIfAbsent(
        List<TimelineDiagnostic.Message> messages,
        TimelineDiagnostic.Message candidate
    ) {
        if (candidate == null) return;
        for (TimelineDiagnostic.Message existing : messages) {
            if (existing == null) continue;
            if (existing.severity() == candidate.severity()
                && existing.entityOrTrack().equals(candidate.entityOrTrack())
                && existing.description().equals(candidate.description())) {
                return;
            }
        }
        messages.add(candidate);
    }
}
