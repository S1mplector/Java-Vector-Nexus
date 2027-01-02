package com.jvn.editor.ui.actioneditor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnEyeFocusProfile;

/**
 * Reads JES timeline code into an {@link AnimationProject}. It is the counterpart of {@link CodeExporter}: a
 * project that is exported and imported again has to come out the same.
 *
 * <p>The code is first parsed like the game does it, except for a mistake of older versions that
 * {@link SequentialGroupBlocks} corrects. That gives the final movement of each entity, but not how the project was
 * built. {@code CodeExporter} therefore writes comments that start with {@code // @jvn-puppeteer-}. If they describe
 * groups, tracks or keyframes, the project is restored from them and the code only contributes audio and event cues.
 * Changes that the user made to the code itself are then carried over by {@link HandEditedTimeline}. Code without
 * these comments, such as code written by hand, is converted track by track.
 *
 * <p>Comments hold {@code key=value} pairs separated by spaces, with URL-encoded texts. Unknown keys and
 * unusable values are ignored, so that a damaged comment loses one entry instead of the whole project.
 */
public class CodeImporter {
    private static final String ENTITY_META_PREFIX = "// @jvn-puppeteer-entity";
    private static final String STAGE_META_PREFIX = "// @jvn-puppeteer-stage";
    private static final String PROJECT_META_PREFIX = "// @jvn-puppeteer-project";
    private static final String GROUP_META_PREFIX = "// @jvn-puppeteer-group";
    private static final String TRACK_META_PREFIX = "// @jvn-puppeteer-track";
    private static final String KEY_META_PREFIX = "// @jvn-puppeteer-key";
    private static final String CUSTOM_KEY_META_PREFIX = "// @jvn-puppeteer-custom-key";
    private static final String ORBIT_META_PREFIX = "// @jvn-puppeteer-orbit";
    private static final String CONSTRAINT_META_PREFIX = "// @jvn-puppeteer-constraint";
    private static final String ANCHOR_META_PREFIX = "// @jvn-puppeteer-anchor";
    private static final String EYE_FOCUS_META_PREFIX = "// @jvn-puppeteer-eye-focus";
    private static final String CUE_META_PREFIX = "// @jvn-puppeteer-cue";

    /**
     * Imports a timeline.
     *
     * @param name name of the project; for {@code null}, blank code gives "Untitled" and other code "imported"
     * @param code timeline code, with or without the {@code timeline} block around it; blank or {@code null}
     *     for an empty project
     * @return a new project
     */
    public static AnimationProject importCode(String name, String code) {
        return importCode(name, code, null);
    }

    /** Staging plain timeline text needs the scene that its offsets were exported against. */
    static AnimationProject importCode(String name, String code, AnimationProject previewBaseline) {
        if (code == null || code.isBlank()) {
            AnimationProject empty = new AnimationProject();
            empty.setName(name != null ? name : "Untitled");
            return empty;
        }

        TimelineData data = SequentialGroupBlocks.parse(
            name != null ? name : "imported", code);

        AnimationProject project = fromTimelineData(data);
        EditorProjectMetadata metadata = parseEditorProjectMetadata(code);
        boolean restoredEditorModel = false;
        if (metadata.hasEditorModel()) {
            project = metadata.restoreProject(project, name);
            restoredEditorModel = true;
        } else {
            metadata.applySettings(project);
            metadata.applyDialogueCues(project);
        }
        applySceneMetadata(project, parseSceneEntitySnapshots(code), parseRestingTransforms(code), !restoredEditorModel);
        project.setStageContext(parseStageContext(code));
        project.setEyeFocusProfiles(metadata.eyeFocusProfiles);
        if (restoredEditorModel) {
            HandEditedTimeline.apply(project, data, code, metadata.precision);
            project.setAuthoredKeyframes();
        } else if (previewBaseline != null) {
            PuppeteerTimelineBaselines.restorePreviewPositions(project, previewBaseline);
        }
        if (!project.hasTimelineContent() && data.getDurationMs() > 0) project.setIntentionalWait(true);
        return project;
    }

    /**
     * Converts a parsed timeline into a project, with its tracks, keyframes, audio cues and event cues.
     * Everything is taken over as the timeline has it: there are no groups, constraints or anchors, and
     * positions stay relative to the entity's place in the scene.
     *
     * <p>The first keyframe of an entity's depth also sets the place of its track in the drawing order. Custom
     * properties that Puppeteer knows, such as {@code effect.blur}, become built-in ones. The duration is at
     * least 100 ms.
     *
     * @param data the timeline as the game reads it
     * @return a new project with the timeline's name
     */
    public static AnimationProject fromTimelineData(TimelineData data) {
        AnimationProject project = new AnimationProject();
        project.setName(data.getName());
        project.setTotalDurationMs(Math.max(data.getDurationMs(), 100));
        project.setLooping(data.isLooping());

        for (TimelineData.Track runtimeTrack : data.getTracks()) {
            EntityTrack editorTrack = project.getOrCreateTrack(runtimeTrack.getEntityName());

            for (TimelineData.Property runtimeProp : TimelineData.Property.values()) {
                PropertyType editorProp = mapPropertyBack(runtimeProp);
                if (editorProp == null) continue;

                for (TimelineData.Keyframe runtimeKf : runtimeTrack.getKeyframes(runtimeProp)) {
                    Keyframe editorKf = new Keyframe(
                        runtimeKf.getTimeMs(),
                        runtimeKf.getValue(),
                        runtimeKf.getEasingSpec(),
                        runtimeKf.getInterpolation()
                    );
                    editorTrack.addKeyframe(editorProp, editorKf);
                }
            }

            // Z keyframes -> layerOrder (use first Z keyframe value)
            if (runtimeTrack.hasKeyframes(TimelineData.Property.Z)) {
                var zKfs = runtimeTrack.getKeyframes(TimelineData.Property.Z);
                if (!zKfs.isEmpty()) {
                    editorTrack.setLayerOrder((int) Math.round(zKfs.get(0).getValue()));
                }
            }

            for (var entry : runtimeTrack.getAllCustomKeyframes().entrySet()) {
                String propertyKey = entry.getKey();
                if (propertyKey == null || propertyKey.isBlank()) continue;
                PropertyType mapped = PropertyType.fromTimelineCustomKey(propertyKey);
                for (TimelineData.Keyframe runtimeKf : entry.getValue()) {
                    Keyframe editorKf = new Keyframe(
                        runtimeKf.getTimeMs(),
                        runtimeKf.getValue(),
                        runtimeKf.getEasingSpec(),
                        runtimeKf.getInterpolation()
                    );
                    if (mapped != null) {
                        editorTrack.addKeyframe(mapped, editorKf);
                    } else {
                        editorTrack.addCustomKeyframe(propertyKey, editorKf);
                    }
                }
            }
        }

        for (TimelineData.AudioCue runtimeCue : data.getAudioCues()) {
            AudioCue editorCue = new AudioCue(
                runtimeCue.getTimeMs(),
                runtimeCue.getTrackPath(),
                runtimeCue.getChannel()
            );
            editorCue.setVolume(runtimeCue.getVolume());
            if (runtimeCue.getFadeInMs() > 0) {
                editorCue.setFadeIn(true);
                editorCue.setFadeDurationMs(runtimeCue.getFadeInMs());
            }
            project.addAudioCue(editorCue);
        }

        // Event cues are stored on the project as editor-side EventCue instances
        for (TimelineData.EventCue runtimeEvt : data.getEventCues()) {
            project.addEditorEventCue(new EditorEventCue(
                runtimeEvt.getTimeMs(),
                runtimeEvt.getType(),
                new java.util.LinkedHashMap<>(runtimeEvt.getPayload())
            ));
        }

        if (data.getDurationMs() > 0 && !project.hasTimelineContent()) project.setIntentionalWait(true);
        return project;
    }

    /** Returns the editor's property for a property of the runtime. */
    static PropertyType mapPropertyBack(TimelineData.Property p) {
        return switch (p) {
            case X -> PropertyType.X;
            case Y -> PropertyType.Y;
            case Z -> PropertyType.Z;
            case PIVOT_X -> PropertyType.PIVOT_X;
            case PIVOT_Y -> PropertyType.PIVOT_Y;
            case ROTATION -> PropertyType.ROTATION;
            case SCALE_X -> PropertyType.SCALE_X;
            case SCALE_Y -> PropertyType.SCALE_Y;
            case MIRROR_X -> PropertyType.MIRROR_X;
            case ALPHA -> PropertyType.ALPHA;
            case VISIBILITY -> PropertyType.VISIBILITY;
            case CAMERA_X -> PropertyType.CAMERA_X;
            case CAMERA_Y -> PropertyType.CAMERA_Y;
            case CAMERA_ZOOM -> PropertyType.CAMERA_ZOOM;
        };
    }

    /**
     * Gives a project the scene that the code was exported with: snapshots of the entities, a track for each
     * and the initial values that apply without keyframes. Values that neither a snapshot nor
     * {@code restingTransforms} has get their neutral value. Nothing happens without snapshots.
     *
     * @param project project to change; may be {@code null}
     * @param snapshots entities of the scene
     * @param restingTransforms rotation and scale without keyframes by entity, where they aren't neutral
     * @param rebaseAutogeneratedKeyframes whether first keyframes that only have the parser's default value get
     *     the entity's value in the scene; this is wrong for a project restored from its own metadata
     */
    private static void applySceneMetadata(
        AnimationProject project,
        List<AnimationProject.SceneEntitySnapshot> snapshots,
        Map<String, Map<PropertyType, Double>> restingTransforms,
        boolean rebaseAutogeneratedKeyframes
    ) {
        if (project == null || snapshots == null || snapshots.isEmpty()) return;
        project.setSceneEntitySnapshots(snapshots);
        Map<String, Map<PropertyType, Double>> baseline = new LinkedHashMap<>();
        for (AnimationProject.SceneEntitySnapshot snapshot : snapshots) {
            if (snapshot == null || snapshot.name().isBlank()) continue;
            project.getOrCreateTrack(snapshot.name());
            Map<PropertyType, Double> props = new EnumMap<>(PropertyType.class);
            props.put(PropertyType.X, snapshot.x());
            props.put(PropertyType.Y, snapshot.y());
            props.put(PropertyType.Z, snapshot.z());
            props.put(PropertyType.PIVOT_X, snapshot.originX());
            props.put(PropertyType.PIVOT_Y, snapshot.originY());
            props.put(PropertyType.ROTATION, 0.0);
            props.put(PropertyType.SCALE_X, 1.0);
            props.put(PropertyType.SCALE_Y, 1.0);
            props.put(PropertyType.MIRROR_X, 0.0);
            props.put(PropertyType.ALPHA, snapshot.alpha());
            props.put(PropertyType.VISIBILITY, snapshot.visible() ? 1.0 : 0.0);
            props.put(PropertyType.MATRIX_MXX, 1.0);
            props.put(PropertyType.MATRIX_MXY, 0.0);
            props.put(PropertyType.MATRIX_MYX, 0.0);
            props.put(PropertyType.MATRIX_MYY, 1.0);
            props.put(PropertyType.MATRIX_TX, 0.0);
            props.put(PropertyType.MATRIX_TY, 0.0);
            props.put(PropertyType.BLUR, 0.0);
            props.put(PropertyType.BRIGHTNESS, 1.0);
            props.putAll(restingTransforms.getOrDefault(snapshot.name(), Map.of()));
            baseline.put(snapshot.name(), props);
        }
        project.setInitialSnapshot(baseline);
        if (rebaseAutogeneratedKeyframes) {
            project.rebaseAutogeneratedStartKeyframes(baseline);
        }
    }

    /**
     * Collects all metadata comments that describe the project itself. Those about scene entities and the stage
     * are read by {@link #parseSceneEntitySnapshots} and {@link #parseStageContext}.
     *
     * @return the metadata, empty if the code has none
     */
    private static EditorProjectMetadata parseEditorProjectMetadata(String code) {
        EditorProjectMetadata metadata = new EditorProjectMetadata();
        if (code == null || code.isBlank()) return metadata;
        for (String rawLine : code.split("\\r?\\n")) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (line.startsWith(PROJECT_META_PREFIX)) {
                metadata.applyProjectAttributes(parseAttributes(line.substring(PROJECT_META_PREFIX.length()).trim()));
            } else if (line.startsWith(GROUP_META_PREFIX)) {
                metadata.groups.add(GroupMeta.from(parseAttributes(line.substring(GROUP_META_PREFIX.length()).trim())));
            } else if (line.startsWith(TRACK_META_PREFIX)) {
                metadata.tracks.add(TrackMeta.from(parseAttributes(line.substring(TRACK_META_PREFIX.length()).trim())));
            } else if (line.startsWith(CUSTOM_KEY_META_PREFIX)) {
                KeyMeta key = KeyMeta.from(parseAttributes(line.substring(CUSTOM_KEY_META_PREFIX.length()).trim()), true);
                if (key != null) metadata.customKeys.add(key);
            } else if (line.startsWith(KEY_META_PREFIX)) {
                KeyMeta key = KeyMeta.from(parseAttributes(line.substring(KEY_META_PREFIX.length()).trim()), false);
                if (key != null) metadata.keys.add(key);
            } else if (line.startsWith(ORBIT_META_PREFIX)) {
                OrbitMeta orbit = OrbitMeta.from(parseAttributes(line.substring(ORBIT_META_PREFIX.length()).trim()));
                if (orbit != null) metadata.orbits.add(orbit);
            } else if (line.startsWith(CONSTRAINT_META_PREFIX)) {
                ConstraintMeta constraint = ConstraintMeta.from(parseAttributes(line.substring(CONSTRAINT_META_PREFIX.length()).trim()));
                if (constraint != null) metadata.constraints.add(constraint);
            } else if (line.startsWith(ANCHOR_META_PREFIX)) {
                AnchorMeta anchor = AnchorMeta.from(parseAttributes(line.substring(ANCHOR_META_PREFIX.length()).trim()));
                if (anchor != null) metadata.anchors.add(anchor);
            } else if (line.startsWith(EYE_FOCUS_META_PREFIX)) {
                VnEyeFocusProfile profile = parseEyeFocusProfile(
                    parseAttributes(line.substring(EYE_FOCUS_META_PREFIX.length()).trim()));
                if (profile != null) metadata.eyeFocusProfiles.add(profile);
            } else if (line.startsWith(CUE_META_PREFIX)) {
                CueMeta cue = CueMeta.from(parseAttributes(line.substring(CUE_META_PREFIX.length()).trim()));
                if (cue != null) metadata.cues.add(cue);
            }
        }
        metadata.groups.removeIf(group -> group == null || group.name().isBlank());
        metadata.tracks.removeIf(track -> track == null || track.name().isBlank());
        return metadata;
    }

    /**
     * What the metadata comments of a timeline say about the project. It is filled while the comments are read
     * and then applied once.
     */
    private static final class EditorProjectMetadata {
        private HandEditedTimeline.Precision precision = new HandEditedTimeline.Precision(false, false);
        private int width, height;
        private Double durationMs;
        private Double playheadMs;
        private Boolean looping;
        private Double loopStartMs;
        private Double loopEndMs;
        private final List<GroupMeta> groups = new ArrayList<>();
        private final List<TrackMeta> tracks = new ArrayList<>();
        private final List<KeyMeta> keys = new ArrayList<>();
        private final List<KeyMeta> customKeys = new ArrayList<>();
        private final List<OrbitMeta> orbits = new ArrayList<>();
        private final List<ConstraintMeta> constraints = new ArrayList<>();
        private final List<AnchorMeta> anchors = new ArrayList<>();
        private final List<VnEyeFocusProfile> eyeFocusProfiles = new ArrayList<>();
        private final List<CueMeta> cues = new ArrayList<>();

        /**
         * Reads the settings of the {@code project} comment. Missing or malformed ones stay {@code null}, so
         * that the values of the code are used.
         */
        void applyProjectAttributes(Map<String, String> attrs) {
            precision = new HandEditedTimeline.Precision(
                "full".equals(attrs.get("precision")), "full".equals(attrs.get("easings")));
            width = parseInt(attrs.get("width"), 0);
            height = parseInt(attrs.get("height"), 0);
            durationMs = parseOptionalDouble(attrs.get("duration"));
            playheadMs = parseOptionalDouble(attrs.get("playhead"));
            looping = parseOptionalBoolean(attrs.get("looping"));
            loopStartMs = parseOptionalDouble(attrs.get("loopStart"));
            loopEndMs = parseOptionalDouble(attrs.get("loopEnd"));
        }

        /**
         * Returns whether there is enough to restore the project from the metadata. Settings, eye focus
         * profiles and dialogue cues alone don't count.
         */
        boolean hasEditorModel() {
            return !groups.isEmpty()
                || !tracks.isEmpty()
                || !keys.isEmpty()
                || !customKeys.isEmpty()
                || !orbits.isEmpty()
                || !constraints.isEmpty()
                || !anchors.isEmpty();
        }

        /**
         * Applies the settings to a project that was converted from code. Settings that the metadata doesn't
         * have stay as they are, except that a missing or invalid loop region is cleared.
         */
        void applySettings(AnimationProject project) {
            applySettings(project, null, null);
        }

        /**
         * Applies the settings to a project. The metadata wins over the converted project.
         *
         * @param project project to change; nothing happens for {@code null}
         * @param runtimeProject the project converted from the code, or {@code null} if {@code project} is that
         *     one
         * @param fallbackName name to use; if blank, that of the converted project
         */
        private void applySettings(AnimationProject project, AnimationProject runtimeProject, String fallbackName) {
            if (project == null) return;
            String resolvedName = fallbackName != null && !fallbackName.isBlank()
                ? fallbackName
                : runtimeProject != null ? runtimeProject.getName() : project.getName();
            project.setName(resolvedName);
            if (width > 0 && height > 0) project.setAuthoredSize(new com.jvn.editor.ui.ProjectViewportSpec.Dimensions(width, height));
            if (durationMs != null) {
                project.setTotalDurationMs(durationMs);
            } else if (runtimeProject != null) {
                project.setTotalDurationMs(runtimeProject.getTotalDurationMs());
            }
            if (playheadMs != null) {
                project.setPlayheadMs(playheadMs);
            } else if (runtimeProject != null) {
                project.setPlayheadMs(runtimeProject.getPlayheadMs());
            }
            if (looping != null) {
                project.setLooping(looping);
            } else if (runtimeProject != null) {
                project.setLooping(runtimeProject.isLooping());
            }
            if (loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs) {
                project.setLoopRegion(loopStartMs, loopEndMs);
            } else if (runtimeProject != null && runtimeProject.hasLoopRegion()) {
                project.setLoopRegion(runtimeProject.getLoopStartMs(), runtimeProject.getLoopEndMs());
            } else {
                project.clearLoopRegion();
            }
        }

        /**
         * Builds a project from the metadata. Groups are created before their members, so that the order of the
         * comments doesn't matter. Audio and event cues come from the code, because the metadata doesn't repeat
         * them; only dialogue cues are read from it.
         *
         * @param runtimeProject the project converted from the code
         * @param fallbackName name of the project; if blank, that of the converted one
         */
        AnimationProject restoreProject(AnimationProject runtimeProject, String fallbackName) {
            AnimationProject restored = new AnimationProject();
            applySettings(restored, runtimeProject, fallbackName);

            for (AudioCue cue : runtimeProject.getAudioCues()) {
                restored.addAudioCue(cue.copy());
            }
            for (EditorEventCue event : runtimeProject.getEditorEventCues()) {
                restored.addEditorEventCue(event.copy());
            }

            for (GroupMeta group : groups) {
                EntityGroup entityGroup = restored.getOrCreateGroup(group.name());
                entityGroup.setLayerOrder(group.layer());
                entityGroup.setExpanded(group.expanded());
                entityGroup.setLocked(group.locked());
            }
            for (GroupMeta group : groups) {
                if (!group.parent().isBlank()) {
                    restored.getOrCreateGroup(group.parent());
                    restored.addGroupToGroup(group.name(), group.parent());
                }
            }

            for (TrackMeta trackMeta : tracks) {
                EntityTrack track = restored.getOrCreateTrack(trackMeta.name());
                track.setLayerOrder(trackMeta.layer());
                track.setExpanded(trackMeta.expanded());
                track.setVisible(trackMeta.visible());
                track.setLocked(trackMeta.locked());
                if (!trackMeta.parent().isBlank()) {
                    restored.getOrCreateGroup(trackMeta.parent());
                    restored.addEntityToGroup(trackMeta.name(), trackMeta.parent());
                }
            }

            for (KeyMeta key : keys) {
                EntityTrack track = resolveMetadataTrack(restored, key);
                if (track == null || key.property() == null) continue;
                track.upsertKeyframe(key.property(), key.toKeyframe());
            }
            for (KeyMeta key : customKeys) {
                EntityTrack track = resolveMetadataTrack(restored, key);
                if (track == null || key.customKey().isBlank()) continue;
                track.upsertCustomKeyframe(key.customKey(), key.toKeyframe());
            }
            for (OrbitMeta orbit : orbits) {
                restored.setOrbitAnchor(orbit.target(), orbit.x(), orbit.y());
                if (!orbit.source().isBlank()) {
                    restored.setOrbitAnchorSource(orbit.target(), orbit.source(), orbit.offsetX(), orbit.offsetY());
                }
            }
            for (ConstraintMeta constraint : constraints) {
                restored.setConstraint(constraint.target(), constraint.toConstraint());
            }
            for (AnchorMeta anchor : anchors) {
                restored.setAnchor(anchor.entity(), new Anchor(anchor.name(), anchor.x(), anchor.y(), anchor.relative()));
            }
            applyDialogueCues(restored);
            return restored;
        }

        /** Adds the dialogue cues as {@code dialogue_marker} events. They exist only in the metadata. */
        void applyDialogueCues(AnimationProject project) {
            if (project == null) return;
            for (CueMeta cue : cues) {
                Map<String, String> payload = new LinkedHashMap<>();
                payload.put("speaker", cue.speaker());
                payload.put("text", cue.text());
                if (!cue.id().isBlank()) payload.put("id", cue.id());
                project.addEditorEventCue(new EditorEventCue(cue.timeMs(), "dialogue_marker", payload));
            }
        }

        /**
         * Returns the track of a keyframe, which is the group's own track for a group. The entity or group is
         * created if needed.
         *
         * @return the track, or {@code null} if the keyframe has no target
         */
        private EntityTrack resolveMetadataTrack(AnimationProject project, KeyMeta key) {
            if (project == null || key == null || key.target().isBlank()) return null;
            if (key.group()) {
                return project.getOrCreateGroup(key.target()).getGroupTrack();
            }
            return project.getOrCreateTrack(key.target());
        }
    }

    /**
     * A group of the project.
     *
     * @param name name of the group
     * @param parent name of the containing group; empty for none
     * @param layer place in the drawing order
     * @param expanded whether its members are shown in the editor
     * @param locked whether it is protected from editing
     */
    private record GroupMeta(String name, String parent, int layer, boolean expanded, boolean locked) {
        /** Reads a group. The name can be empty; the caller removes such groups. */
        static GroupMeta from(Map<String, String> attrs) {
            return new GroupMeta(
                decode(attrs.get("name")),
                decode(attrs.get("parent")),
                parseInt(attrs.get("layer"), 0),
                parseBoolean(attrs.get("expanded"), true),
                parseBoolean(attrs.get("locked"), false)
            );
        }
    }

    /**
     * Editor settings of an entity's track. Its keyframes are separate {@link KeyMeta}s.
     *
     * @param name name of the entity
     * @param parent name of the containing group; empty for none
     * @param visible whether the preview shows the entity
     * @param expanded whether the track is unfolded in the timeline
     * @param locked whether it is protected from editing
     * @param layer place in the drawing order
     */
    private record TrackMeta(String name, String parent, boolean visible, boolean expanded, boolean locked, int layer) {
        /** Reads a track. The name can be empty; the caller removes such tracks. */
        static TrackMeta from(Map<String, String> attrs) {
            return new TrackMeta(
                decode(attrs.get("name")),
                decode(attrs.get("parent")),
                parseBoolean(attrs.get("visible"), true),
                parseBoolean(attrs.get("expanded"), true),
                parseBoolean(attrs.get("locked"), false),
                parseInt(attrs.get("layer"), 0)
            );
        }
    }

    /**
     * A point that an entity turns around.
     *
     * @param target entity that turns
     * @param x x position of the point
     * @param y y position of the point
     * @param source entity that the point follows; empty for a fixed point
     * @param offsetX horizontal distance of the point from the source
     * @param offsetY vertical distance of the point from the source
     */
    private record OrbitMeta(String target, double x, double y, String source, double offsetX, double offsetY) {
        /** Reads an orbit anchor, or returns {@code null} if it has no target. */
        static OrbitMeta from(Map<String, String> attrs) {
            String target = decode(attrs.get("target"));
            if (target.isBlank()) return null;
            return new OrbitMeta(
                target,
                TextValues.parseFiniteDouble(attrs.get("x"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("y"), 0.0),
                decode(attrs.get("source")),
                TextValues.parseFiniteDouble(attrs.get("offsetX"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("offsetY"), 0.0)
            );
        }
    }

    /**
     * A line of dialogue marked on the timeline.
     *
     * @param timeMs time in milliseconds
     * @param speaker who speaks; may be empty
     * @param text what is said; may be empty
     * @param id id of the marker; may be empty
     */
    private record CueMeta(double timeMs, String speaker, String text, String id) {
        /** Reads a dialogue cue, or returns {@code null} if its time is missing or negative. */
        static CueMeta from(Map<String, String> attrs) {
            double timeMs = TextValues.parseFiniteDouble(attrs.get("time"), -1);
            if (timeMs < 0) return null;
            return new CueMeta(
                timeMs,
                decode(attrs.get("speaker")),
                decode(attrs.get("text")),
                decode(attrs.get("id"))
            );
        }
    }

    /** A constraint of an entity, see {@link Constraint}. */
    private record ConstraintMeta(
        String target,
        Constraint.Type type,
        String source,
        double offsetX,
        double offsetY,
        boolean inheritRotation,
        boolean inheritScale
    ) {
        /** Reads a constraint, or returns {@code null} if an entity is missing or the type is unknown. */
        static ConstraintMeta from(Map<String, String> attrs) {
            String target = decode(attrs.get("target"));
            String source = decode(attrs.get("source"));
            Constraint.Type type = PuppeteerRigStore.parseConstraintType(decode(attrs.get("type")));
            if (target.isBlank() || source.isBlank() || type == null) return null;
            return new ConstraintMeta(
                target,
                type,
                source,
                TextValues.parseFiniteDouble(attrs.get("offsetX"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("offsetY"), 0.0),
                parseBoolean(attrs.get("inheritRot"), true),
                parseBoolean(attrs.get("inheritScale"), true)
            );
        }

        /** Returns the constraint for the project. */
        Constraint toConstraint() {
            return new Constraint(type, source, offsetX, offsetY, inheritRotation, inheritScale);
        }
    }

    /** A named anchor of an entity, see {@link Anchor}. */
    private record AnchorMeta(String entity, String name, double x, double y, boolean relative) {
        /**
         * Reads an anchor, or returns {@code null} if the entity or the name is missing. Missing positions are
         * 0.5, the middle of the entity.
         */
        static AnchorMeta from(Map<String, String> attrs) {
            String entity = decode(attrs.get("entity"));
            String name = decode(attrs.get("name"));
            if (entity.isBlank() || name.isBlank()) return null;
            return new AnchorMeta(
                entity,
                name,
                TextValues.parseFiniteDouble(attrs.get("x"), 0.5),
                TextValues.parseFiniteDouble(attrs.get("y"), 0.5),
                parseBoolean(attrs.get("relative"), true)
            );
        }
    }

    /**
     * A keyframe of an entity or a group.
     *
     * @param target name of the entity or group
     * @param group whether the target is a group
     * @param property built-in property; {@code null} for a custom one
     * @param customKey key of the custom property; empty for a built-in one
     * @param timeMs time in milliseconds
     * @param value value of the property
     * @param easingSpec easing on the way to the keyframe
     * @param interpolation how the value changes on the way
     */
    private record KeyMeta(
        String target,
        boolean group,
        PropertyType property,
        String customKey,
        double timeMs,
        double value,
        EasingSpec easingSpec,
        Easing.Interpolation interpolation
    ) {
        /**
         * Reads a keyframe. An easing that can't be read becomes linear.
         *
         * @param attrs attributes of the comment
         * @param custom whether the comment is about a custom property
         * @return the keyframe, or {@code null} if the target or the property is missing or unknown
         */
        static KeyMeta from(Map<String, String> attrs, boolean custom) {
            String target = decode(attrs.get("target"));
            if (target.isBlank()) return null;
            String kind = decode(attrs.get("kind"));
            PropertyType property = custom ? null : parseProperty(attrs.get("prop"));
            String customKey = custom ? decode(attrs.get("key")) : "";
            if (!custom && property == null) return null;
            if (custom && customKey.isBlank()) return null;
            EasingSpec easingSpec = EasingSpec.tryParse(decode(attrs.get("easing")));
            if (easingSpec == null) easingSpec = EasingSpec.of(Easing.Type.LINEAR);
            return new KeyMeta(
                target,
                "group".equalsIgnoreCase(kind),
                property,
                customKey,
                TextValues.parseFiniteDouble(attrs.get("time"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("value"), 0.0),
                easingSpec,
                parseInterpolation(decode(attrs.get("interp")))
            );
        }

        /** Returns the keyframe for a track. */
        Keyframe toKeyframe() {
            return new Keyframe(timeMs, value, easingSpec, interpolation);
        }
    }

    /**
     * Reads how a character's eyes follow a target. {@code layer1} to {@code layer9} name the layers for the
     * directions as on a number pad.
     *
     * @return the profile, or {@code null} if it names no character
     */
    private static VnEyeFocusProfile parseEyeFocusProfile(Map<String, String> attrs) {
        if (attrs == null || attrs.isEmpty()) return null;
        String character = decode(attrs.get("character"));
        if (character.isBlank()) return null;
        Map<Integer, String> layers = new LinkedHashMap<>();
        for (int keypad = 1; keypad <= 9; keypad++) {
            String layer = decode(attrs.get("layer" + keypad));
            if (!layer.isBlank()) {
                layers.put(keypad, layer);
            }
        }
        return new VnEyeFocusProfile(
            character,
            decode(attrs.get("expression")),
            decode(attrs.get("sourceAnchor")),
            TextValues.parseFiniteDouble(attrs.get("sourceX"), 0.5),
            TextValues.parseFiniteDouble(attrs.get("sourceY"), 0.26),
            TextValues.parseFiniteDouble(attrs.get("deadZone"), 0.12),
            TextValues.parseFiniteDouble(attrs.get("maxNudge"), 3.0),
            TextValues.parseFiniteDouble(attrs.get("strength"), 1.0),
            layers
        );
    }

    /**
     * Reads the entities of the scene that the code was exported with. Missing values are neutral. If the
     * visible part of an entity is missing, it is worked out from its position, size and origin; if its base
     * position in the game is missing, it is the position.
     *
     * @return the entities in the order of the comments; those without a name are left out
     */
    private static List<AnimationProject.SceneEntitySnapshot> parseSceneEntitySnapshots(String code) {
        if (code == null || code.isBlank()) return List.of();
        List<AnimationProject.SceneEntitySnapshot> snapshots = new ArrayList<>();
        for (String rawLine : code.split("\\r?\\n")) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (!line.startsWith(ENTITY_META_PREFIX)) continue;
            Map<String, String> attrs = parseAttributes(line.substring(ENTITY_META_PREFIX.length()).trim());
            String name = decode(attrs.get("name"));
            if (name.isBlank()) continue;
            snapshots.add(new AnimationProject.SceneEntitySnapshot(
                name,
                decode(attrs.get("type")),
                decode(attrs.get("image")),
                TextValues.parseFiniteDouble(attrs.get("x"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("y"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("w"), 1.0),
                TextValues.parseFiniteDouble(attrs.get("h"), 1.0),
                TextValues.parseFiniteDouble(attrs.get("ox"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("oy"), 0.0),
                TextValues.parseFiniteDouble(attrs.get("z"), 0.0),
                !"0".equals(attrs.getOrDefault("visible", "1")),
                TextValues.parseFiniteDouble(attrs.get("alpha"), 1.0),
                TextValues.parseFiniteDouble(attrs.get("vminx"), TextValues.parseFiniteDouble(attrs.get("x"), 0.0) - TextValues.parseFiniteDouble(attrs.get("ox"), 0.0) * TextValues.parseFiniteDouble(attrs.get("w"), 1.0)),
                TextValues.parseFiniteDouble(attrs.get("vminy"), TextValues.parseFiniteDouble(attrs.get("y"), 0.0) - TextValues.parseFiniteDouble(attrs.get("oy"), 0.0) * TextValues.parseFiniteDouble(attrs.get("h"), 1.0)),
                TextValues.parseFiniteDouble(attrs.get("vmaxx"), TextValues.parseFiniteDouble(attrs.get("x"), 0.0) - TextValues.parseFiniteDouble(attrs.get("ox"), 0.0) * TextValues.parseFiniteDouble(attrs.get("w"), 1.0) + TextValues.parseFiniteDouble(attrs.get("w"), 1.0)),
                TextValues.parseFiniteDouble(attrs.get("vmaxy"), TextValues.parseFiniteDouble(attrs.get("y"), 0.0) - TextValues.parseFiniteDouble(attrs.get("oy"), 0.0) * TextValues.parseFiniteDouble(attrs.get("h"), 1.0) + TextValues.parseFiniteDouble(attrs.get("h"), 1.0)),
                TextValues.parseFiniteDouble(attrs.get("rbx"), TextValues.parseFiniteDouble(attrs.get("x"), 0.0)),
                TextValues.parseFiniteDouble(attrs.get("rby"), TextValues.parseFiniteDouble(attrs.get("y"), 0.0))
            ));
        }
        return snapshots;
    }

    /**
     * Reads the rotation and scale that the entities of the scene have without keyframes. Only values that aren't
     * neutral are written, and older versions didn't write any.
     *
     * @return the values by entity; empty for entities with a neutral rotation and scale
     */
    private static Map<String, Map<PropertyType, Double>> parseRestingTransforms(String code) {
        Map<String, Map<PropertyType, Double>> transforms = new LinkedHashMap<>();
        for (String rawLine : code.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (!line.startsWith(ENTITY_META_PREFIX)) continue;
            Map<String, String> attrs = parseAttributes(line.substring(ENTITY_META_PREFIX.length()).trim());
            Map<PropertyType, Double> values = new EnumMap<>(PropertyType.class);
            CodeExporter.RESTING_TRANSFORM.forEach((attribute, property) -> {
                Double value = parseOptionalDouble(attrs.get(attribute));
                if (value != null) values.put(property, value);
            });
            // Snapshots trim the name as well.
            if (!values.isEmpty()) transforms.put(decode(attrs.get("name")).trim(), values);
        }
        return transforms;
    }

    /**
     * Reads the stage preset that was used while the timeline was made. Only the first stage comment counts.
     *
     * @return the stage, or {@code null} if there is none or it has no id
     */
    private static AnimationProject.StageContext parseStageContext(String code) {
        if (code == null || code.isBlank()) return null;
        for (String rawLine : code.split("\\r?\\n")) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (!line.startsWith(STAGE_META_PREFIX)) continue;
            Map<String, String> attrs = parseAttributes(line.substring(STAGE_META_PREFIX.length()).trim());
            String id = decode(attrs.get("id"));
            if (id.isBlank()) return null;
            return new AnimationProject.StageContext(
                id,
                decode(attrs.get("source")),
                decode(attrs.get("bg")),
                decode(attrs.get("subject")),
                Math.max(0, (int) TextValues.parseFiniteDouble(attrs.get("lights"), 0.0)),
                Math.max(0, (int) TextValues.parseFiniteDouble(attrs.get("occluders"), 0.0)),
                Math.max(0, (int) TextValues.parseFiniteDouble(attrs.get("zones"), 0.0))
            );
        }
        return null;
    }

    /**
     * Reads the {@code key=value} pairs of a comment. They are separated by whitespace, which encoded values
     * never contain. Parts without a key are ignored, and a repeated key gets its last value.
     *
     * @return the values as written, still encoded
     */
    private static Map<String, String> parseAttributes(String raw) {
        Map<String, String> attrs = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) return attrs;
        for (String token : raw.split("\\s+")) {
            int equals = token.indexOf('=');
            if (equals <= 0) continue;
            String key = token.substring(0, equals).trim();
            String value = token.substring(equals + 1).trim();
            if (!key.isBlank()) attrs.put(key, value);
        }
        return attrs;
    }

    /**
     * Decodes a URL-encoded value. A blank value gives an empty text, and one that isn't encoded properly is
     * returned as it is.
     */
    private static String decode(String raw) {
        if (raw == null || raw.isBlank()) return "";
        try {
            return URLDecoder.decode(raw, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return raw;
        }
    }

    /** Reads a number, or returns {@code null} if it is missing, malformed or not finite. */
    private static Double parseOptionalDouble(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            double value = Double.parseDouble(raw);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Reads a whole number, or returns the fallback if it is missing or malformed. */
    private static int parseInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    /** Reads a yes or no value, or returns {@code null} if it is missing. Unknown words count as no. */
    private static Boolean parseOptionalBoolean(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return parseBoolean(raw, false);
    }

    /**
     * Reads {@code 1}, {@code true} or {@code yes} and their opposites in any case. Anything else gives the
     * fallback.
     */
    private static boolean parseBoolean(String raw, boolean fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String normalized = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("1".equals(normalized) || "true".equals(normalized) || "yes".equals(normalized)) return true;
        if ("0".equals(normalized) || "false".equals(normalized) || "no".equals(normalized)) return false;
        return fallback;
    }

    /** Reads an interpolation in any case, or returns {@code TWEEN} if it is missing or unknown. */
    private static Easing.Interpolation parseInterpolation(String raw) {
        if (raw == null || raw.isBlank()) return Easing.Interpolation.TWEEN;
        try {
            return Easing.Interpolation.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Easing.Interpolation.TWEEN;
        }
    }

    /** Returns the property with a code such as {@code scaleX}, or {@code null} if there is none. Case matters. */
    private static PropertyType parseProperty(String raw) {
        String code = decode(raw);
        if (code.isBlank()) return null;
        for (PropertyType property : PropertyType.values()) {
            if (property.getCode().equals(code)) return property;
        }
        return null;
    }
}
