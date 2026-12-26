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
 * Checks a timeline before its code is exported or it is registered for the game. Findings of severity
 * {@code ERROR} block the action; the user may accept warnings.
 */
final class PuppeteerVerification {
    private static final int MAX_TIMELINE_NAME_LENGTH = 96;
    private static final String TIMELINE_NAME_RULES =
        "Use letters, numbers, underscores, dashes, or dots. Do not use spaces, slashes, '..', or reserved device names.";
    private static final Set<String> RESERVED_FILE_NAMES = Set.of(
        "con", "prn", "aux", "nul",
        "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
        "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9"
    );

    enum Mode {
        EXPORT_CODE,
        REGISTER_RUNTIME
    }

    private PuppeteerVerification() {
    }

    static List<TimelineDiagnostic.Message> diagnose(
        AnimationProject project,
        Set<String> knownEntities,
        File projectRoot,
        Mode mode
    ) {
        return diagnose(project, knownEntities, projectRoot, mode, null, null);
    }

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

    static boolean isValidTimelineName(String rawName) {
        return validateTimelineName(rawName).stream()
            .noneMatch(message -> message.severity() == TimelineDiagnostic.Severity.ERROR);
    }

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

    private static boolean isAbsolutePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) return false;
        return Path.of(rawPath.trim()).isAbsolute();
    }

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

    private static TimelineDiagnostic.Severity mapSeverity(TimelineDataDiagnostics.Severity severity) {
        if (severity == null) return TimelineDiagnostic.Severity.INFO;
        return switch (severity) {
            case ERROR -> TimelineDiagnostic.Severity.ERROR;
            case WARNING -> TimelineDiagnostic.Severity.WARNING;
            case INFO -> TimelineDiagnostic.Severity.INFO;
        };
    }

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
