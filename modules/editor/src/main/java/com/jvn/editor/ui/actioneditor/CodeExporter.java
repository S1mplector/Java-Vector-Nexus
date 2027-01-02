package com.jvn.editor.ui.actioneditor;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.core.vn.VnEyeFocusProfile;

/**
 * Writes an {@link AnimationProject} as JES timeline code. Comments in the code hold what the timeline itself
 * can't express, so that {@link CodeImporter} can restore the project.
 */
public class CodeExporter {
    /** What the code for a project looks like. The older forms are only used to recognize code that nobody edited. */
    enum Format {
        CURRENT(true, true, true),
        /**
         * Loses the easing on the way to keyframes at fractions of a microsecond, because the end of an action and
         * the start of the next one were rounded differently. A mirrored member of a group that changes its scale is
         * mirrored twice. An entity that appears or disappears right after a keyframe does so too early if that
         * keyframe didn't change anything, and members of groups can do so at the wrong keyframe. X and Y of a member of a
         * group have the easing of the other axis where only that one has a keyframe. An entity that is attached to another
         * one doesn't follow what that one is attached to, nor its mirroring. Of two keyframes within half a millisecond,
         * the second one has the easing of the first. Values that change in many tiny steps don't change at all.
         * Custom properties of the camera are written twice. A property that always has its neutral value isn't
         * written, although the entity can have another value when the timeline starts.
         * An entity that turns around a point outside of its picture turns around the edge of the picture instead.
         */
        UNEVEN_ROUNDING(false, true, true),
        /** Rough where a group and its member both move, and wrong where the position and the pivot are both keyed. */
        ONE_EASING_PER_STRETCH(false, false, true),
        /** Like {@link #ONE_EASING_PER_STRETCH}, with one action for both axes even if their easing or times differ. */
        JOINED_AXES(false, false, false);

        /** Whether the code is that of this version. */
        private final boolean current;
        /** Whether movements of groups, constraints and pivots are divided where one easing can't describe them. */
        private final boolean fitted;
        /** Whether axes with different easings or times get their own actions. */
        private final boolean separateAxes;

        Format(boolean current, boolean fitted, boolean separateAxes) {
            this.current = current;
            this.fitted = fitted;
            this.separateAxes = separateAxes;
        }

        /**
         * Returns the length of an action in milliseconds. Starts are written in microseconds, so the length has to
         * be that between two rounded times. Otherwise the action ends slightly after the next one starts, and the
         * game puts a keyframe of its own between them.
         */
        private double duration(double startTime, double endTime) {
            return current ? quantizeTime(endTime) - quantizeTime(startTime) : endTime - startTime;
        }

        /**
         * Returns whether a stretch between two keyframes needs an action. Tiny changes are left out until they add
         * up to one that matters.
         *
         * @param start value at the start of the stretch
         * @param end value at its end
         * @param written value of the last action, which is what the game has at the start
         */
        private boolean changes(double start, double end, double written) {
            return Math.abs(end - start) > VALUE_TOLERANCE || (current && Math.abs(end - written) > VALUE_TOLERANCE);
        }
    }

    /** Smaller changes of a value aren't written. */
    private static final double VALUE_TOLERANCE = 0.001;
    private static final double TIME_QUANTIZATION_FACTOR = 1000.0; // 0.001ms
    /** Attributes of an entity's comment for values that {@link AnimationProject.SceneEntitySnapshot} doesn't have. */
    static final Map<String, PropertyType> RESTING_TRANSFORM = Collections.unmodifiableMap(new TreeMap<>(Map.of(
        "rot", PropertyType.ROTATION, "sx", PropertyType.SCALE_X, "sy", PropertyType.SCALE_Y)));

    public static String exportNamed(AnimationProject project, String name) {
        return exportNamed(project, name, false);
    }

    public static String exportNamed(AnimationProject project, String name, boolean exportNestedBlocks) {
        return exportNamed(project, name, exportNestedBlocks, false);
    }

    public static String exportNamed(AnimationProject project, String name, boolean exportNestedBlocks, boolean blocking) {
        String body = export(project, exportNestedBlocks);
        StringBuilder sb = new StringBuilder();
        sb.append("// Timeline: ").append(name).append("\n");
        sb.append("// Usage in VNS: @external jes_timeline ").append(name);
        if (blocking) {
            sb.append(" wait");
        }
        sb.append("\n\n");
        appendSceneEntityMetadata(sb, project);
        appendStageMetadata(sb, project);
        appendEditorProjectMetadata(sb, project);
        appendDialogueCueMetadata(sb, project);
        sb.append(body);
        return sb.toString();
    }

    /** Keeps reopen metadata inside the block so copying a VNS block preserves it. */
    public static String exportEditableInline(AnimationProject project, boolean nested) {
        StringBuilder metadata = new StringBuilder();
        appendSceneEntityMetadata(metadata, project);
        appendStageMetadata(metadata, project);
        appendEditorProjectMetadata(metadata, project);
        appendDialogueCueMetadata(metadata, project);
        String body = export(project, nested);
        int opening = body.indexOf('{');
        if (opening < 0) throw new IllegalStateException("Export has no timeline block.");
        return body.substring(0, opening + 1) + "\n" + metadata + body.substring(opening + 1);
    }

    private static void appendSceneEntityMetadata(StringBuilder sb, AnimationProject project) {
        if (sb == null || project == null || project.getSceneEntitySnapshotsView().isEmpty()) return;
        sb.append("// Puppeteer scene metadata. Runtime parsers ignore these comments.\n");
        for (AnimationProject.SceneEntitySnapshot entity : project.getSceneEntitySnapshotsView().values()) {
            if (entity == null || entity.name().isBlank()) continue;
            sb.append("// @jvn-puppeteer-entity")
                .append(" name=").append(encode(entity.name()))
                .append(" type=").append(encode(entity.type()))
                .append(" image=").append(encode(entity.imagePath()))
                .append(" x=").append(formatMetadataNumber(entity.x()))
                .append(" y=").append(formatMetadataNumber(entity.y()))
                .append(" rbx=").append(formatMetadataNumber(entity.runtimeBaseX()))
                .append(" rby=").append(formatMetadataNumber(entity.runtimeBaseY()))
                .append(" w=").append(formatMetadataNumber(entity.width()))
                .append(" h=").append(formatMetadataNumber(entity.height()))
                .append(" ox=").append(formatMetadataNumber(entity.originX()))
                .append(" oy=").append(formatMetadataNumber(entity.originY()))
                .append(" vminx=").append(formatMetadataNumber(entity.visualMinX()))
                .append(" vminy=").append(formatMetadataNumber(entity.visualMinY()))
                .append(" vmaxx=").append(formatMetadataNumber(entity.visualMaxX()))
                .append(" vmaxy=").append(formatMetadataNumber(entity.visualMaxY()))
                .append(" z=").append(formatMetadataNumber(entity.z()))
                .append(" visible=").append(entity.visible() ? "1" : "0")
                .append(" alpha=").append(formatMetadataNumber(entity.alpha()));
            appendRestingTransform(sb, project, entity.name());
            sb.append("\n");
        }
        sb.append("\n");
    }

    /**
     * Adds the rotation and scale that an entity has without keyframes, as far as they aren't neutral. The movement of
     * a group is calculated from them, so without them the importer would take unedited code for edited.
     */
    private static void appendRestingTransform(StringBuilder sb, AnimationProject project, String entity) {
        for (Map.Entry<String, PropertyType> attribute : RESTING_TRANSFORM.entrySet()) {
            Double value = project.getInitialSnapshotValue(entity, attribute.getValue());
            if (value == null || value == attribute.getValue().getDefaultValue()) continue;
            sb.append(' ').append(attribute.getKey()).append('=').append(formatMetadataNumber(value));
        }
    }

    private static void appendStageMetadata(StringBuilder sb, AnimationProject project) {
        if (sb == null || project == null) return;
        AnimationProject.StageContext stage = project.getStageContext();
        if (stage == null || !stage.isPresent()) return;
        sb.append("// Puppeteer stage metadata. Runtime parsers ignore these comments.\n");
        sb.append("// @jvn-puppeteer-stage")
            .append(" id=").append(encode(stage.presetId()))
            .append(" source=").append(encode(stage.sourcePath()))
            .append(" bg=").append(encode(stage.backgroundTag()))
            .append(" subject=").append(encode(stage.subjectTag()))
            .append(" lights=").append(Math.max(0, stage.lightCount()))
            .append(" occluders=").append(Math.max(0, stage.occluderCount()))
            .append(" zones=").append(Math.max(0, stage.responseZoneCount()))
            .append("\n\n");
    }

    private static void appendEditorProjectMetadata(StringBuilder sb, AnimationProject project) {
        if (sb == null || project == null) return;
        sb.append("// Puppeteer editor metadata. Runtime parsers ignore these comments.\n");
        sb.append("// @jvn-puppeteer-project")
            .append(" schema=2 precision=full")
            .append(" duration=").append(formatMetadataNumber(project.getTotalDurationMs()))
            .append(" playhead=").append(formatMetadataNumber(project.getPlayheadMs()))
            .append(" looping=").append(project.isLooping() ? "1" : "0");
        if (hasEasingParameters(project)) sb.append(" easings=full");
        if (project.authoredSize() != null) {
            sb.append(" width=").append(project.authoredSize().width())
                .append(" height=").append(project.authoredSize().height());
        }
        if (project.hasLoopRegion()) {
            sb.append(" loopStart=").append(formatMetadataNumber(project.getLoopStartMs()))
                .append(" loopEnd=").append(formatMetadataNumber(project.getLoopEndMs()));
        }
        sb.append("\n");

        for (EntityGroup group : project.getGroups()) {
            if (group == null || group.getName() == null || group.getName().isBlank()) continue;
            sb.append("// @jvn-puppeteer-group")
                .append(" name=").append(encode(group.getName()))
                .append(" parent=").append(encode(group.getParentGroupName()))
                .append(" layer=").append(group.getLayerOrder())
                .append(" expanded=").append(group.isExpanded() ? "1" : "0")
                .append(" locked=").append(group.isLocked() ? "1" : "0")
                .append("\n");
        }

        for (EntityTrack track : project.getTracks()) {
            appendTrackMetadata(sb, track);
            appendTrackKeyframeMetadata(sb, track, false);
        }
        for (EntityGroup group : project.getGroups()) {
            if (group == null) continue;
            appendTrackKeyframeMetadata(sb, group.getGroupTrack(), true);
        }
        appendRiggingMetadata(sb, project);
        sb.append("\n");
    }

    private static void appendDialogueCueMetadata(StringBuilder sb, AnimationProject project) {
        if (sb == null || project == null) return;
        List<EditorEventCue> cues = project.getEditorEventCues().stream()
            .filter(cue -> cue != null && "dialogue_marker".equalsIgnoreCase(cue.getType()))
            .toList();
        if (cues.isEmpty()) return;

        sb.append("// Puppeteer dialogue cue metadata. Runtime parsers ignore these comments.\n");
        for (EditorEventCue cue : cues) {
            String speaker = cue.getPayloadValue("speaker");
            String text = cue.getPayloadValue("text");
            String id = cue.getPayloadValue("id");
            sb.append("// @jvn-puppeteer-cue")
                .append(" time=").append(formatMetadataNumber(cue.getTimeMs()))
                .append(" speaker=").append(encode(speaker))
                .append(" text=").append(encode(text));
            if (!id.isBlank()) {
                sb.append(" id=").append(encode(id));
            }
            sb.append("\n");
            String speakerForComment = sanitizeForInlineComment(speaker);
            String textForComment = sanitizeForInlineComment(text);
            sb.append("// cue: ");
            if (!speakerForComment.isBlank()) {
                sb.append(speakerForComment).append(" — ");
            }
            sb.append("\"").append(textForComment).append("\"\n");
        }
        sb.append("\n");
    }

    private static String sanitizeForInlineComment(String raw) {
        if (raw == null) return "";
        return raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").replace("\"", "'").trim();
    }

    private static void appendTrackMetadata(StringBuilder sb, EntityTrack track) {
        if (sb == null || track == null || track.getEntityName() == null || track.getEntityName().isBlank()) return;
        sb.append("// @jvn-puppeteer-track")
            .append(" name=").append(encode(track.getEntityName()))
            .append(" parent=").append(encode(track.getParentGroupName()))
            .append(" visible=").append(track.isVisible() ? "1" : "0")
            .append(" expanded=").append(track.isExpanded() ? "1" : "0")
            .append(" locked=").append(track.isLocked() ? "1" : "0")
            .append(" layer=").append(track.getLayerOrder())
            .append("\n");
    }

    private static void appendRiggingMetadata(StringBuilder sb, AnimationProject project) {
        if (sb == null || project == null) return;
        for (Map.Entry<String, double[]> entry : project.getOrbitAnchorsView().entrySet()) {
            String target = entry.getKey();
            double[] anchor = entry.getValue();
            if (target == null || target.isBlank() || anchor == null || anchor.length < 2) continue;
            sb.append("// @jvn-puppeteer-orbit")
                .append(" target=").append(encode(target))
                .append(" x=").append(formatMetadataNumber(anchor[0]))
                .append(" y=").append(formatMetadataNumber(anchor[1]));
            String source = project.getOrbitAnchorSourcesView().get(target);
            if (source != null && !source.isBlank()) {
                sb.append(" source=").append(encode(source));
                double[] offset = project.getOrbitAnchorSourceOffsetsView().get(target);
                if (offset != null && offset.length >= 2) {
                    sb.append(" offsetX=").append(formatMetadataNumber(offset[0]))
                        .append(" offsetY=").append(formatMetadataNumber(offset[1]));
                }
            }
            sb.append("\n");
        }

        for (Map.Entry<String, Constraint> entry : project.getConstraintsView().entrySet()) {
            String target = entry.getKey();
            Constraint constraint = entry.getValue();
            if (target == null || target.isBlank() || constraint == null || constraint.getType() == null) continue;
            sb.append("// @jvn-puppeteer-constraint")
                .append(" target=").append(encode(target))
                .append(" type=").append(encode(constraint.getType().name()))
                .append(" source=").append(encode(constraint.getTargetEntityName()))
                .append(" offsetX=").append(formatMetadataNumber(constraint.getOffsetX()))
                .append(" offsetY=").append(formatMetadataNumber(constraint.getOffsetY()))
                .append(" inheritRot=").append(constraint.isInheritRotation() ? "1" : "0")
                .append(" inheritScale=").append(constraint.isInheritScale() ? "1" : "0")
                .append("\n");
        }

        for (Map.Entry<String, Map<String, Anchor>> entityEntry : project.getEntityAnchorsView().entrySet()) {
            String entity = entityEntry.getKey();
            Map<String, Anchor> anchors = entityEntry.getValue();
            if (entity == null || entity.isBlank() || anchors == null || anchors.isEmpty()) continue;
            for (Anchor anchor : anchors.values()) {
                if (anchor == null || anchor.getName() == null || anchor.getName().isBlank()) continue;
                sb.append("// @jvn-puppeteer-anchor")
                    .append(" entity=").append(encode(entity))
                    .append(" name=").append(encode(anchor.getName()))
                    .append(" x=").append(formatMetadataNumber(anchor.getX()))
                    .append(" y=").append(formatMetadataNumber(anchor.getY()))
                    .append(" relative=").append(anchor.isRelative() ? "1" : "0")
                    .append("\n");
            }
        }

        for (VnEyeFocusProfile profile : project.getEyeFocusProfilesView().values()) {
            if (profile == null || profile.characterId().isBlank()) continue;
            sb.append("// @jvn-puppeteer-eye-focus")
                .append(" character=").append(encode(profile.characterId()))
                .append(" expression=").append(encode(profile.expression()))
                .append(" sourceAnchor=").append(encode(profile.sourceAnchor()))
                .append(" sourceX=").append(formatMetadataNumber(profile.sourceX()))
                .append(" sourceY=").append(formatMetadataNumber(profile.sourceY()))
                .append(" deadZone=").append(formatMetadataNumber(profile.deadZone()))
                .append(" maxNudge=").append(formatMetadataNumber(profile.maxNudgePx()))
                .append(" strength=").append(formatMetadataNumber(profile.strength()));
            for (int keypad = 1; keypad <= 9; keypad++) {
                String layerId = profile.layerIdFor(keypad);
                if (layerId != null && !layerId.isBlank()) {
                    sb.append(" layer").append(keypad).append("=").append(encode(layerId));
                }
            }
            sb.append("\n");
        }
    }

    private static void appendTrackKeyframeMetadata(StringBuilder sb, EntityTrack track, boolean groupTrack) {
        if (sb == null || track == null || track.getEntityName() == null || track.getEntityName().isBlank()) return;
        String target = track.getEntityName();
        String kind = groupTrack ? "group" : "entity";
        for (PropertyType property : PropertyType.values()) {
            for (Keyframe keyframe : track.getKeyframes(property)) {
                appendKeyframeMetadata(sb, target, kind, property, null, keyframe);
            }
        }
        for (String customKey : track.getAnimatedCustomProperties()) {
            if (customKey == null || customKey.isBlank()) continue;
            for (Keyframe keyframe : track.getCustomKeyframes(customKey)) {
                appendKeyframeMetadata(sb, target, kind, null, customKey, keyframe);
            }
        }
    }

    private static void appendKeyframeMetadata(
        StringBuilder sb,
        String target,
        String kind,
        PropertyType property,
        String customKey,
        Keyframe keyframe
    ) {
        if (sb == null || target == null || target.isBlank() || keyframe == null) return;
        boolean custom = customKey != null && !customKey.isBlank();
        sb.append(custom ? "// @jvn-puppeteer-custom-key" : "// @jvn-puppeteer-key")
            .append(" target=").append(encode(target))
            .append(" kind=").append(encode(kind))
            .append(custom
                ? " key=" + encode(customKey)
                : " prop=" + encode(property != null ? property.getCode() : ""))
            .append(" time=").append(formatMetadataNumber(keyframe.getTimeMs()))
            .append(" value=").append(formatMetadataNumber(keyframe.getValue()))
            .append(" easing=").append(encode(exactEasing(keyframe.getEasingSpec())))
            .append(" interp=").append(encode(keyframe.getInterpolation().name().toLowerCase(Locale.ROOT)))
            .append("\n");
    }

    /** Returns whether any keyframe has an easing with parameters, such as a curve that was drawn by hand. */
    static boolean hasEasingParameters(AnimationProject project) {
        List<EntityTrack> tracks = new ArrayList<>();
        project.getTracks().forEach(tracks::add);
        project.getGroups().forEach(group -> tracks.add(group.getGroupTrack()));
        for (EntityTrack track : tracks) {
            for (PropertyType property : track.getAnimatedProperties()) {
                if (track.getKeyframes(property).stream().anyMatch(Keyframe::hasEasingParams)) return true;
            }
            for (String key : track.getAnimatedCustomProperties()) {
                if (track.getCustomKeyframes(key).stream().anyMatch(Keyframe::hasEasingParams)) return true;
            }
        }
        return false;
    }

    /**
     * Returns an easing like {@link EasingSpec#toDslString}, but with all digits of its parameters. Timeline code
     * has only four decimals. That is enough to play it, but not to calculate the movement of a group again and
     * compare it with the code.
     */
    private static String exactEasing(EasingSpec easing) {
        if (!easing.hasParameters()) return easing.toDslString();
        List<String> parameters = new ArrayList<>();
        if (easing.isExtension()) {
            easing.getNamedParameters().forEach((name, value) -> parameters.add(name + ": " + formatMetadataNumber(value)));
            return easing.getExtensionId() + "(" + String.join(", ", parameters) + ")";
        }
        for (double value : easing.getParameters()) parameters.add(formatMetadataNumber(value));
        String code = easing.toDslString();
        return code.substring(0, code.indexOf('(') + 1) + String.join(", ", parameters) + ")";
    }

    private static String encode(String raw) {
        return URLEncoder.encode(raw != null ? raw : "", StandardCharsets.UTF_8);
    }

    private static List<Double> collectUniqueTimes(List<Keyframe> list1, List<Keyframe> list2) {
        Map<Long, Double> timeMap = new TreeMap<>();
        for (Keyframe kf : list1) {
            long key = Math.round(kf.getTimeMs() * TIME_QUANTIZATION_FACTOR);
            timeMap.putIfAbsent(key, kf.getTimeMs());
        }
        if (list2 != null) {
            for (Keyframe kf : list2) {
                long key = Math.round(kf.getTimeMs() * TIME_QUANTIZATION_FACTOR);
                timeMap.putIfAbsent(key, kf.getTimeMs());
            }
        }
        return new ArrayList<>(timeMap.values());
    }

    public static String export(AnimationProject project) {
        return export(project, false);
    }

    public static String export(AnimationProject project, boolean exportNestedBlocks) {
        return export(project, exportNestedBlocks, Format.CURRENT);
    }

    /** Writes the timeline block in the given format. */
    static String export(AnimationProject project, boolean exportNestedBlocks, Format format) {
        if (project == null) return "timeline {\n}\n";

        StringBuilder sb = new StringBuilder();
        sb.append("timeline {\n");

        List<TimelineEvent> allEvents = collectEvents(project, format);
        
        if (allEvents.isEmpty() && project.hasIntentionalWait()) {
            sb.append("  wait ").append(formatNumber(project.getTotalDurationMs())).append("\n");
        } else if (exportNestedBlocks) {
            if (!allEvents.isEmpty() || project.hasTimelineContent()) {
                appendScheduledEvents(sb, byTarget(allEvents), project.getTotalDurationMs(), simultaneous ->
                    appendNestedEvents(sb, project, simultaneous));
            }
        } else {
            appendScheduledEvents(sb, allEvents, project.getTotalDurationMs(), simultaneous ->
                appendSimultaneousEvents(sb, simultaneous, "  "));
        }

        sb.append("}\n");
        return sb.toString();
    }

    /** Returns the events with those of each target together, in the order in which the targets first occur. */
    private static List<TimelineEvent> byTarget(List<TimelineEvent> events) {
        Map<String, List<TimelineEvent>> eventsByTarget = new LinkedHashMap<>();
        for (TimelineEvent event : events) {
            eventsByTarget.computeIfAbsent(event.target, target -> new ArrayList<>()).add(event);
        }
        return eventsByTarget.values().stream().flatMap(List::stream).toList();
    }

    /**
     * Writes events that start at the same time, with those of group members in {@code [group]} and
     * {@code [character]} blocks. Other events follow after the groups.
     *
     * <p>The blocks only show the structure and the game ignores them. They must therefore not contain a
     * {@code wait}, which would delay everything after them as well.
     */
    private static void appendNestedEvents(StringBuilder sb, AnimationProject project, List<TimelineEvent> events) {
        Map<String, List<TimelineEvent>> remaining = new LinkedHashMap<>();
        for (TimelineEvent event : events) {
            remaining.computeIfAbsent(event.target, target -> new ArrayList<>()).add(event);
        }
        for (String group : project.getRootGroupNames()) {
            sb.append(groupBlock(project, group, "  ", remaining));
        }
        appendSimultaneousEvents(sb, remaining.values().stream().flatMap(List::stream).toList(), "  ");
    }

    /**
     * Returns the block of a group with its own events and those of its members.
     *
     * @param remaining events by target; those that the block contains are removed
     * @return the block, or an empty text if none of the events belongs in it
     */
    private static String groupBlock(
            AnimationProject project, String groupName, String indent, Map<String, List<TimelineEvent>> remaining) {
        EntityGroup group = project.getGroup(groupName);
        if (group == null) return "";
        StringBuilder content = new StringBuilder();
        appendSimultaneousEvents(content, takeEvents(remaining, groupName), indent + "  ");
        for (String childGroup : group.getChildGroupNames()) {
            content.append(groupBlock(project, childGroup, indent + "  ", remaining));
        }
        for (EntityTrack track : project.getTracks()) {
            if (!groupName.equals(track.getParentGroupName())) continue;
            List<TimelineEvent> events = takeEvents(remaining, track.getEntityName());
            if (events.isEmpty()) continue;
            content.append(indent).append("  [character ").append(track.getEntityName()).append("]\n");
            appendSimultaneousEvents(content, events, indent + "    ");
            content.append(indent).append("  [/character]\n");
        }
        if (content.isEmpty()) return "";
        return indent + "[group " + groupName + "]\n" + content + indent + "[/group]\n";
    }

    private static List<TimelineEvent> takeEvents(Map<String, List<TimelineEvent>> remaining, String target) {
        List<TimelineEvent> events = remaining.remove(target);
        return events != null ? events : List.of();
    }

    private static List<TimelineEvent> collectEvents(AnimationProject project) {
        return collectEvents(project, Format.CURRENT);
    }

    private static List<TimelineEvent> collectEvents(AnimationProject project, Format format) {
        List<TimelineEvent> events = new ArrayList<>();
        EntityTrack cameraTrack = null;

        // First pass: find entities whose orbit anchor should be emitted as a pivot
        // command rather than exporting the arc X/Y positions. This produces a clean
        // pivot+rotate that VnRenderer can apply without the entity visually drifting.
        Set<String> orbitPivotEntities = new java.util.HashSet<>();
        if (project != null) {
            for (EntityTrack track : project.getTracks()) {
                String entity = track.getEntityName();
                if (!project.hasOrbitAnchor(entity)) continue;
                if (!project.hasEffectiveAnimation(entity, PropertyType.ROTATION)) continue;
                if (project.isOrbitPivotAtRisk(entity)) continue;
                if (format.current && !isInPicture(orbitPivot(project, entity))) continue;
                orbitPivotEntities.add(entity);
            }
        }

        for (EntityTrack track : project.getTracks()) {
            String entity = track.getEntityName();

            emitSnapshotPivotSeedEvent(events, project, entity, track, orbitPivotEntities.contains(entity));
            if (orbitPivotEntities.contains(entity)) {
                emitOrbitPivotEvent(events, project, entity);
            } else {
                collectPropertyEvents(events, project, entity, track, PropertyType.X, PropertyType.Y, "move", true, format);
            }
            collectPropertyEvents(events, project, entity, track, PropertyType.Z, null, "depth", true, format);
            collectPropertyEvents(events, project, entity, track, PropertyType.PIVOT_X, PropertyType.PIVOT_Y, "pivot", true, format);
            collectPropertyEvents(events, project, entity, track, PropertyType.ROTATION, null, "rotate", true, format);
            collectPropertyEvents(events, project, entity, track, PropertyType.SCALE_X, PropertyType.SCALE_Y, "scale", true, format);
            collectPropertyEvents(events, project, entity, track, PropertyType.MIRROR_X, null, "mirror", true, format);
            collectPropertyEvents(events, project, entity, track, PropertyType.ALPHA, null, "fade", true, format);
            collectVisibilityEvents(events, project, entity, track, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_MXX, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_MXY, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_MYX, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_MYY, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_TX, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.MATRIX_TY, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.BLUR, format);
            collectTimelineCustomPropertyEvents(events, entity, track, PropertyType.BRIGHTNESS, format);
            boolean runtimeCamera = TimelinePanel.RUNTIME_CAMERA_TARGET.equals(entity);
            if (!runtimeCamera || !format.current) collectCustomPropertyEvents(events, entity, track, format);

            if (cameraTrack == null &&
                (track.hasKeyframes(PropertyType.CAMERA_X)
                    || track.hasKeyframes(PropertyType.CAMERA_Y)
                    || track.hasKeyframes(PropertyType.CAMERA_ZOOM)
                    || track.hasKeyframes(PropertyType.CAMERA_DOF_FOCUS)
                    || track.hasKeyframes(PropertyType.CAMERA_DOF_STRENGTH)
                    || track.hasKeyframes(PropertyType.CAMERA_DOF_MAX_BLUR)
                    || (runtimeCamera && hasAnyCustomKeys(track)))) {
                cameraTrack = track;
            }
        }

        if (cameraTrack != null) {
            collectPropertyEvents(events, null, "__camera__", cameraTrack, PropertyType.CAMERA_X, PropertyType.CAMERA_Y, "cameraMove", false, format);
            collectPropertyEvents(events, null, "__camera__", cameraTrack, PropertyType.CAMERA_ZOOM, null, "cameraZoom", false, format);
            collectTimelineCustomPropertyEvents(events, "__camera__", cameraTrack, PropertyType.CAMERA_DOF_FOCUS, format);
            collectTimelineCustomPropertyEvents(events, "__camera__", cameraTrack, PropertyType.CAMERA_DOF_STRENGTH, format);
            collectTimelineCustomPropertyEvents(events, "__camera__", cameraTrack, PropertyType.CAMERA_DOF_MAX_BLUR, format);
            // An entity can have keyframes for the camera too, but its custom properties are its own.
            if (!format.current || TimelinePanel.RUNTIME_CAMERA_TARGET.equals(cameraTrack.getEntityName())) {
                collectCustomPropertyEvents(events, "__camera__", cameraTrack, format);
            }
        }

        for (AudioCue cue : project.getAudioCues()) {
            if (cue == null || cue.getAudioFile() == null || cue.getAudioFile().isBlank()) continue;
            TimelineEvent ev = new TimelineEvent();
            ev.actionType = "playAudio";
            ev.target = cue.getAudioFile().trim();
            ev.startTime = Math.max(0, cue.getTimeMs());
            ev.duration = 0;
            ev.props.put("volume", cue.getVolume());
            boolean isMusic = "music".equalsIgnoreCase(cue.getChannel());
            ev.props.put("loop", isMusic);
            ev.props.put("bgm", isMusic);
            // Without a channel, the cue is read as music or sound, depending on bgm.
            if (!isMusic && !"sound".equalsIgnoreCase(cue.getChannel())) ev.props.put("channel", cue.getChannel());
            if (cue.isFadeIn() && cue.getFadeDurationMs() > 0) ev.props.put("fadein", cue.getFadeDurationMs());
            events.add(ev);
        }

        for (EditorEventCue evt : project.getEditorEventCues()) {
            if (evt == null || evt.getType().isBlank()) continue;
            if ("dialogue_marker".equalsIgnoreCase(evt.getType())) continue;
            TimelineEvent ev = new TimelineEvent();
            ev.actionType = mapActionTypeForEventCue(evt);
            ev.target = resolveActionTarget(evt, ev.actionType);
            ev.startTime = Math.max(0, evt.getTimeMs());
            ev.duration = 0;
            for (Map.Entry<String, String> entry : evt.getPayloadView().entrySet()) {
                if (!"target".equals(entry.getKey()) || "event".equals(ev.actionType)) {
                    ev.props.put(entry.getKey(), entry.getValue());
                }
            }
            if ("event".equals(ev.actionType)) {
                ev.target = evt.getType();
            }
            events.add(ev);
        }

        return events;
    }

    /**
     * VN timeline layer proxies default to a 0,0 origin, while Puppeteer scene
     * snapshots often represent character layers with a center/bottom origin.
     * Seed any missing pivot axis before pivot-sensitive transforms so pasted
     * VNS code mirrors/rotates/scales around the same point as the preview.
     */
    private static void emitSnapshotPivotSeedEvent(
        List<TimelineEvent> events,
        AnimationProject project,
        String target,
        EntityTrack track,
        boolean hasOrbitPivot
    ) {
        if (events == null || project == null || target == null || target.isBlank() || track == null) return;
        AnimationProject.SceneEntitySnapshot snap = project.getSceneEntitySnapshotsView().get(target);
        if (snap == null) return;

        boolean hasScaleOrMirror =
            project.hasEffectiveAnimation(target, PropertyType.SCALE_X)
                || project.hasEffectiveAnimation(target, PropertyType.SCALE_Y)
                || project.hasEffectiveAnimation(target, PropertyType.MIRROR_X);
        boolean hasRotation = project.hasEffectiveAnimation(target, PropertyType.ROTATION);
        if (!hasScaleOrMirror && (!hasRotation || hasOrbitPivot)) return;

        boolean needsX = !track.hasKeyframes(PropertyType.PIVOT_X)
            && Math.abs(snap.originX()) > 0.001;
        boolean needsY = !track.hasKeyframes(PropertyType.PIVOT_Y)
            && Math.abs(snap.originY()) > 0.001;
        if (!needsX && !needsY) return;

        TimelineEvent ev = new TimelineEvent();
        ev.actionType = "pivot";
        ev.target = target;
        ev.startTime = 0.0;
        ev.duration = 0.0;
        if (needsX) ev.props.put("ox", snap.originX());
        if (needsY) ev.props.put("oy", snap.originY());
        events.add(ev);
    }

    private static String mapActionTypeForEventCue(EditorEventCue cue) {
        if (cue == null || cue.getType() == null) return "event";
        String normalized = cue.getType().trim().toLowerCase(Locale.ROOT);
        if ("scene".equals(normalized)) return cue.getType().trim();
        if (("expression".equals(normalized)
            || "show".equals(normalized)
            || "hide".equals(normalized)
            || "replace".equals(normalized))
            && !cue.getPayloadValue("target").isBlank()) {
            return cue.getType().trim();
        }
        return "event";
    }

    private static String resolveActionTarget(EditorEventCue cue, String actionType) {
        if (cue == null || actionType == null) return "";
        if ("scene".equalsIgnoreCase(actionType)) {
            return cue.getPayloadValue("target");
        }
        if ("event".equalsIgnoreCase(actionType)) {
            return cue.getType();
        }
        return cue.getPayloadValue("target");
    }

    private static void collectPropertyEvents(
        List<TimelineEvent> events,
        AnimationProject project,
        String target,
        EntityTrack track,
        PropertyType p1,
        PropertyType p2,
        String actionType,
        boolean effective,
        Format format
    ) {
        if (track == null) return;
        AnimationProject source = effective ? project : null;
        List<Keyframe> list1 = exportedKeyframes(source, target, track, p1, format);
        List<Keyframe> list2 = p2 != null ? exportedKeyframes(source, target, track, p2, format) : null;
        if (!format.separateAxes || canShareActions(list1, list2, format)) {
            collectPropertyEvents(events, project, target, track, p1, p2, actionType, source, format, list1, list2);
        } else {
            collectPropertyEvents(events, project, target, track, p1, p2, actionType, source, format, list1, List.of());
            collectPropertyEvents(events, project, target, track, p1, p2, actionType, source, format, List.of(), list2);
        }
    }

    /** Returns the keyframes to write. {@code project} is null for the camera, which has no groups or pivot. */
    private static List<Keyframe> exportedKeyframes(
        AnimationProject project, String target, EntityTrack track, PropertyType property, Format format) {
        if (project == null) return track.getKeyframes(property);
        if (!format.fitted) return project.getRoughEffectiveKeyframes(target, property);
        List<Keyframe> keyframes = format.current
            ? project.getEffectiveKeyframes(target, property)
            : project.getFormerEffectiveKeyframes(target, property);
        if (project.getSceneEntitySnapshot(target) == null || !PivotOffsets.applies(track, property)) return keyframes;
        return PivotOffsets.fit(track, property, keyframes,
            time -> exportedValue(project, target, track, property, format, time));
    }

    /** Returns the value to write for a time. A position still includes the entity's place in the scene. */
    private static double exportedValue(
        AnimationProject project, String target, EntityTrack track, PropertyType property, Format format, double timeMs) {
        if (project == null) return track.getValueAt(property, timeMs);
        double value = format.current
            ? project.computeDetachedValueAt(target, property, timeMs)
            : project.computeValueAt(target, property, timeMs, property.getDefaultValue());
        return format.fitted ? value - PivotOffsets.at(project, target, property, timeMs) : value;
    }

    /** An action has one duration and one easing, so axes that change differently need their own actions. */
    private static boolean canShareActions(List<Keyframe> list1, List<Keyframe> list2, Format format) {
        if (list1.isEmpty() || list2 == null || list2.isEmpty()) return true;
        List<Double> times = collectUniqueTimes(list1, list2);
        for (List<Keyframe> list : List.of(list1, list2)) {
            for (int i = 1; i < list.size(); i++) {
                Keyframe start = list.get(i - 1);
                Keyframe end = list.get(i);
                if (Math.abs(end.getValue() - start.getValue()) <= 0.001) continue;
                for (double time : times) {
                    if (time <= start.getTimeMs() + 0.0005 || time > end.getTimeMs() + 0.0005) continue;
                    Keyframe style = findKeyframeAt(list1, time, format);
                    if (style == null) style = findKeyframeAt(list2, time, format);
                    // Only a linear change can be divided at a keyframe of the other axis.
                    boolean divided = time < end.getTimeMs() - 0.0005;
                    if (style == null || !sameStyle(style, end) || (divided && !isLinear(end))) return false;
                }
            }
        }
        return true;
    }

    private static boolean sameStyle(Keyframe a, Keyframe b) {
        return a.getInterpolation() == b.getInterpolation()
            && a.getEasingSpec().toDslString().equals(b.getEasingSpec().toDslString());
    }

    private static boolean isLinear(Keyframe keyframe) {
        return keyframe.getInterpolation() == Easing.Interpolation.TWEEN
            && keyframe.getEasingSpec().getType() == Easing.Type.LINEAR;
    }

    private static void collectPropertyEvents(
        List<TimelineEvent> events,
        AnimationProject project,
        String target,
        EntityTrack track,
        PropertyType p1,
        PropertyType p2,
        String actionType,
        AnimationProject source,
        Format format,
        List<Keyframe> list1,
        List<Keyframe> list2
    ) {
        boolean hasP1 = !list1.isEmpty();
        boolean hasP2 = p2 != null && list2 != null && !list2.isEmpty();

        if (!hasP1 && !hasP2) return;

        List<Double> times = collectUniqueTimes(list1, list2);
        List<TimelineEvent> changes = new ArrayList<>();
        double written1 = hasP1 ? exportedValue(source, target, track, p1, format, 0.0) : 0;
        double written2 = hasP2 ? exportedValue(source, target, track, p2, format, 0.0) : 0;
        for (int i = 0; i < times.size() - 1; i++) {
            double startTime = times.get(i);
            double endTime = times.get(i + 1);
            double duration = format.duration(startTime, endTime);

            double startVal1 = exportedValue(source, target, track, p1, format, startTime);
            double endVal1 = exportedValue(source, target, track, p1, format, endTime);
            double startVal2 = p2 != null ? exportedValue(source, target, track, p2, format, startTime) : 0;
            double endVal2 = p2 != null ? exportedValue(source, target, track, p2, format, endTime) : 0;

            boolean changed = (hasP1 && format.changes(startVal1, endVal1, written1))
                || (hasP2 && format.changes(startVal2, endVal2, written2));
            if (!changed) continue;
            written1 = endVal1;
            written2 = endVal2;

            Keyframe endKf = findKeyframeAt(list1, endTime, format);
            if (endKf == null && list2 != null) endKf = findKeyframeAt(list2, endTime, format);

            TimelineEvent ev = new TimelineEvent();
            ev.actionType = actionType;
            ev.target = target;
            ev.startTime = startTime;
            ev.duration = duration;
            ev.easingSpec = endKf != null ? endKf.getEasingSpec() : EasingSpec.of(Easing.Type.LINEAR);
            ev.interpolation = endKf != null
                ? endKf.getInterpolation()
                : Easing.Interpolation.TWEEN;

            putPropertyEventProps(ev, project, target, actionType, hasP1, hasP2, endVal1, endVal2);

            changes.add(ev);
        }
        emitInitialPropertyEvent(
            events, project, target, track, p1, p2, actionType, source, format, hasP1, hasP2, !changes.isEmpty());
        events.addAll(changes);
    }

    private static void emitInitialPropertyEvent(
        List<TimelineEvent> events,
        AnimationProject project,
        String target,
        EntityTrack track,
        PropertyType p1,
        PropertyType p2,
        String actionType,
        AnimationProject source,
        Format format,
        boolean hasP1,
        boolean hasP2,
        boolean changesLater
    ) {
        if (events == null || track == null || actionType == null) return;
        double value1 = hasP1 ? exportedValue(source, target, track, p1, format, 0.0) : 0.0;
        double value2 = hasP2 && p2 != null ? exportedValue(source, target, track, p2, format, 0.0) : 0.0;

        TimelineEvent ev = new TimelineEvent();
        ev.actionType = actionType;
        ev.target = target;
        ev.startTime = 0.0;
        ev.duration = 0.0;
        putPropertyEventProps(ev, project, target, actionType, hasP1, hasP2, value1, value2);
        ev.props.entrySet().removeIf(entry -> {
            double value = ((Number) entry.getValue()).doubleValue();
            PropertyType property = Set.of("y", "oy", "sy").contains(entry.getKey()) ? p2 : p1;
            return Math.abs(value - defaultActionPropValue(actionType, entry.getKey())) <= VALUE_TOLERANCE
                && !(format.current && needsNeutralStart(project, target, track, property, value, changesLater));
        });
        if (!ev.props.isEmpty()) {
            events.add(ev);
        }
    }

    /**
     * Returns whether a property that starts with its neutral value has to be set at the start of the timeline.
     *
     * <p>It has to if the entity is known to have another value by then. If its value isn't known, the author's
     * keyframes still have to have an effect, such as ending the zoom of an earlier timeline. They are only left out
     * if the property changes later, because the game then begins that change with the neutral value.
     *
     * @param value value at the start, in the form in which code has it
     * @param changesLater whether another action for the property follows
     */
    private static boolean needsNeutralStart(AnimationProject project, String target, EntityTrack track,
            PropertyType property, double value, boolean changesLater) {
        Double resting = RestingValues.inCode(project, target, property);
        if (resting != null) return Math.abs(resting - value) > VALUE_TOLERANCE;
        return !changesLater && track.hasKeyframes(property);
    }

    private static void putPropertyEventProps(
        TimelineEvent ev,
        AnimationProject project,
        String target,
        String actionType,
        boolean hasP1,
        boolean hasP2,
        double value1,
        double value2
    ) {
        if (ev == null || actionType == null) return;
        switch (actionType) {
            case "move" -> {
                AnimationProject.SceneEntitySnapshot snap = project != null
                    ? project.getSceneEntitySnapshotsView().get(target) : null;
                double ox = snap != null ? snap.runtimeBaseX() : 0.0;
                double oy = snap != null ? snap.runtimeBaseY() : 0.0;
                if (hasP1) ev.props.put("x", value1 - ox);
                if (hasP2) ev.props.put("y", value2 - oy);
            }
            case "depth" -> {
                if (hasP1) ev.props.put("z", value1);
            }
            case "pivot" -> {
                if (hasP1) ev.props.put("ox", value1);
                if (hasP2) ev.props.put("oy", value2);
            }
            case "rotate" -> {
                if (hasP1) ev.props.put("deg", value1);
            }
            case "scale" -> {
                if (hasP1) ev.props.put("sx", value1);
                if (hasP2) ev.props.put("sy", value2);
            }
            case "mirror" -> {
                if (hasP1) ev.props.put("mirrorX", value1);
            }
            case "fade" -> {
                if (hasP1) ev.props.put("alpha", value1);
            }
            case "cameraMove" -> {
                if (hasP1) ev.props.put("x", value1);
                if (hasP2) ev.props.put("y", value2);
            }
            case "cameraZoom" -> {
                if (hasP1) ev.props.put("zoom", value1);
            }
        }
    }

    private static double defaultActionPropValue(String actionType, String propKey) {
        if ("scale".equals(actionType) && ("sx".equals(propKey) || "sy".equals(propKey))) return 1.0;
        if ("fade".equals(actionType) && "alpha".equals(propKey)) return 1.0;
        if ("cameraZoom".equals(actionType) && "zoom".equals(propKey)) return 1.0;
        return 0.0;
    }

    private static void collectVisibilityEvents(
        List<TimelineEvent> events,
        AnimationProject project,
        String target,
        EntityTrack track,
        Format format
    ) {
        if (track == null) return;
        List<Keyframe> keyframes = exportedKeyframes(project, target, track, PropertyType.VISIBILITY, format);
        if (keyframes.isEmpty()) return;

        double previous = keyframes.get(0).getValue();
        boolean hasLaterChange = false;
        for (int i = 1; i < keyframes.size(); i++) {
            Keyframe keyframe = keyframes.get(i);
            if (keyframe != null && Math.abs(keyframe.getValue() - previous) > 0.001) {
                hasLaterChange = true;
                break;
            }
        }

        if (hasLaterChange || Math.abs(previous - PropertyType.VISIBILITY.getDefaultValue()) > 0.001
            || (format.current && needsNeutralStart(project, target, track, PropertyType.VISIBILITY, previous, false))) {
            TimelineEvent initial = new TimelineEvent();
            initial.actionType = "visible";
            initial.target = target;
            initial.startTime = 0.0;
            initial.props.put("value", previous >= 0.5);
            events.add(initial);
        }

        double writtenTime = 0.0;
        for (int i = 1; i < keyframes.size(); i++) {
            Keyframe keyframe = keyframes.get(i);
            if (keyframe == null) continue;
            double current = keyframe.getValue();
            if (Math.abs(current - previous) <= 0.001) continue;
            double stretchStart = keyframes.get(i - 1).getTimeMs();
            if (format.current && keyframe.getInterpolation() == Easing.Interpolation.STEP && stretchStart > writtenTime) {
                // The game changes a step right after the keyframe before it, so that one has to be in the code.
                TimelineEvent start = new TimelineEvent();
                start.actionType = "visible";
                start.target = target;
                start.startTime = stretchStart;
                start.interpolation = Easing.Interpolation.HOLD;
                start.props.put("value", previous >= 0.5);
                events.add(start);
            }
            writtenTime = keyframe.getTimeMs();
            TimelineEvent ev = new TimelineEvent();
            ev.actionType = "visible";
            ev.target = target;
            ev.startTime = Math.max(0.0, keyframe.getTimeMs());
            ev.easingSpec = keyframe.getEasingSpec();
            ev.interpolation = keyframe.getInterpolation();
            ev.props.put("value", current >= 0.5);
            events.add(ev);
            previous = current;
        }
    }

    private static void collectTimelineCustomPropertyEvents(
        List<TimelineEvent> events,
        String target,
        EntityTrack track,
        PropertyType property,
        Format format
    ) {
        if (track == null || property == null || !property.isTimelineCustomProperty()) return;
        List<Keyframe> keyframes = track.getKeyframes(property);
        if (keyframes.isEmpty()) {
            collectCustomPropertyEvents(events, target, track, property.getTimelineCustomKey(), property.getDefaultValue(), format);
            return;
        }
        collectCustomKeyframeEvents(
            events,
            target,
            property.getTimelineCustomKey(),
            keyframes,
            property.getDefaultValue(),
            format
        );
    }

    private static void collectCustomPropertyEvents(
        List<TimelineEvent> events, String target, EntityTrack track, Format format) {
        if (track == null) return;
        for (String propertyKey : track.getAnimatedCustomProperties()) {
            if (propertyKey == null || propertyKey.isBlank()) continue;
            collectCustomPropertyEvents(events, target, track, propertyKey, defaultCustomPropertyValue(target, propertyKey), format);
        }
    }

    private static void collectCustomPropertyEvents(
        List<TimelineEvent> events,
        String target,
        EntityTrack track,
        String propertyKey,
        double defaultValue,
        Format format
    ) {
        if (track == null || propertyKey == null || propertyKey.isBlank()) return;
        List<Keyframe> keyframes = track.getCustomKeyframes(propertyKey);
        if (keyframes.isEmpty()) return;
        collectCustomKeyframeEvents(events, target, propertyKey, keyframes, defaultValue, format);
    }

    private static void collectCustomKeyframeEvents(
        List<TimelineEvent> events,
        String target,
        String propertyKey,
        List<Keyframe> keyframes,
        double defaultValue,
        Format format
    ) {
        if (events == null || propertyKey == null || propertyKey.isBlank() || keyframes == null || keyframes.isEmpty()) return;
        String normalizedKey = propertyKey.trim();
        Keyframe first = keyframes.get(0);
        if (first == null) return;
        // Blur and the like can be left over from an earlier timeline, so that a neutral value has an effect as well.
        boolean constant = keyframes.stream().allMatch(keyframe ->
            keyframe != null && Math.abs(keyframe.getValue() - first.getValue()) <= VALUE_TOLERANCE);
        if (Math.abs(first.getValue() - defaultValue) > VALUE_TOLERANCE || (format.current && constant)) {
            TimelineEvent ev = new TimelineEvent();
            ev.actionType = actionTypeForCustomProperty(normalizedKey);
            ev.target = target;
            ev.startTime = 0.0;
            if ("property".equals(ev.actionType)) {
                ev.props.put("key", normalizedKey);
            }
            ev.props.put("value", first.getValue());
            events.add(ev);
        }

        double written = first.getValue();
        for (int i = 0; i + 1 < keyframes.size(); i++) {
            Keyframe start = keyframes.get(i);
            Keyframe end = keyframes.get(i + 1);
            if (start == null || end == null) continue;
            double duration = format.duration(start.getTimeMs(), end.getTimeMs());
            if (duration < 0.0) continue;
            if (!format.changes(start.getValue(), end.getValue(), written)) continue;
            written = end.getValue();

            TimelineEvent ev = new TimelineEvent();
            ev.actionType = actionTypeForCustomProperty(normalizedKey);
            ev.target = target;
            ev.startTime = Math.max(0.0, start.getTimeMs());
            ev.duration = Math.max(0.0, duration);
            ev.easingSpec = end.getEasingSpec();
            ev.interpolation = end.getInterpolation();
            if ("property".equals(ev.actionType)) {
                ev.props.put("key", normalizedKey);
            }
            ev.props.put("value", end.getValue());
            events.add(ev);
        }
    }

    /**
     * For an entity whose rotation is orbit-anchored, emit a single instant {@code pivot}
     * event instead of arc X/Y moves.  The pivot fractions are derived from the orbit
     * anchor world position and the entity snapshot dimensions so that VnRenderer rotates
     * the sprite around the intended anchor point rather than around the sprite's top-left.
     */
    private static void emitOrbitPivotEvent(
            List<TimelineEvent> events,
            AnimationProject project,
            String entity) {
        double[] pivot = orbitPivot(project, entity);
        if (pivot == null) return;

        // Place this at the start of the first rotation interval so it lands in the
        // same parallel block as the rotate command.
        List<Keyframe> rotKfs = project.getEffectiveKeyframes(entity, PropertyType.ROTATION);
        double startTime = 0.0;
        for (int i = 0; i + 1 < rotKfs.size(); i++) {
            double sv = rotKfs.get(i).getValue();
            double ev2 = rotKfs.get(i + 1).getValue();
            if (Math.abs(ev2 - sv) > 0.001) {
                startTime = rotKfs.get(i).getTimeMs();
                break;
            }
        }

        TimelineEvent ev = new TimelineEvent();
        ev.actionType = "pivot";
        ev.target = entity;
        ev.startTime = startTime;
        ev.duration = 0.0;
        ev.props.put("ox", pivot[0]);
        ev.props.put("oy", pivot[1]);
        events.add(ev);
    }

    /**
     * Returns the point that an entity turns around as fractions of its width and height, or {@code null} if it has no
     * orbit anchor or isn't in the scene. Values below 0 or above 1 are outside of its picture.
     */
    private static double[] orbitPivot(AnimationProject project, String entity) {
        double[] anchor = project.getOrbitAnchorsView().get(entity);
        AnimationProject.SceneEntitySnapshot snap = project.getSceneEntitySnapshotsView().get(entity);
        if (anchor == null || snap == null || snap.width() <= 0 || snap.height() <= 0) return null;
        return new double[] {
            (anchor[0] - snap.x()) / snap.width() + snap.originX(),
            (anchor[1] - snap.y()) / snap.height() + snap.originY()};
    }

    /** Returns whether the game can turn an entity around a point. It limits pivots to 0 through 1. */
    private static boolean isInPicture(double[] pivot) {
        return pivot != null && Math.max(Math.abs(pivot[0] - 0.5), Math.abs(pivot[1] - 0.5)) <= 0.5 + VALUE_TOLERANCE;
    }

    private static String actionTypeForCustomProperty(String propertyKey) {
        if ("effect.brightness".equals(propertyKey) || "effect.exposure".equals(propertyKey)) {
            return "brightness";
        }
        return "property";
    }

    /** Returns the keyframe at a time, or {@code null} if the closest one is half a millisecond or more away. */
    private static Keyframe findKeyframeAt(List<Keyframe> list, double time, Format format) {
        Keyframe closest = null;
        for (Keyframe kf : list) {
            double distance = Math.abs(kf.getTimeMs() - time);
            if (distance >= 0.5 || (closest != null && distance >= Math.abs(closest.getTimeMs() - time))) continue;
            closest = kf;
            if (!format.current) break;
        }
        return closest;
    }

    /**
     * Writes events in order of time, with the waits between them and until the end of the timeline.
     *
     * @param writer writes events that start at the same time
     */
    private static void appendScheduledEvents(
        StringBuilder sb,
        List<TimelineEvent> events,
        double totalDurationMs,
        Consumer<List<TimelineEvent>> writer
    ) {
        Map<Double, List<TimelineEvent>> byTime = new TreeMap<>();
        for (TimelineEvent e : events) {
            byTime.computeIfAbsent(quantizeTime(e.startTime), k -> new ArrayList<>()).add(e);
        }

        double currentTime = 0.0;
        for (Map.Entry<Double, List<TimelineEvent>> entry : byTime.entrySet()) {
            double time = entry.getKey();
            if (time > currentTime + 0.0005) {
                sb.append("  wait ").append(formatNumber(time - currentTime)).append("\n");
            }
            writer.accept(entry.getValue());
            currentTime = time;
        }

        double duration = Double.isFinite(totalDurationMs) ? Math.max(0.0, totalDurationMs) : 0.0;
        if (duration > currentTime + 0.0005) {
            sb.append("  wait ").append(formatNumber(duration - currentTime)).append("\n");
        }
    }

    /** Writes events that start at the same time, in a {@code parallel} block if there are several. */
    private static void appendSimultaneousEvents(StringBuilder sb, List<TimelineEvent> events, String indent) {
        if (events.size() == 1) {
            sb.append(formatEvent(events.get(0), indent));
        } else if (!events.isEmpty()) {
            sb.append(indent).append("parallel {\n");
            for (TimelineEvent event : events) sb.append(formatEvent(event, indent + "  "));
            sb.append(indent).append("}\n");
        }
    }

    private static double quantizeTime(double timeMs) {
        if (!Double.isFinite(timeMs)) return 0.0;
        return Math.round(Math.max(0.0, timeMs) * TIME_QUANTIZATION_FACTOR) / TIME_QUANTIZATION_FACTOR;
    }

    private static String formatEvent(TimelineEvent ev, String indent) {
        StringBuilder sb = new StringBuilder();
        if ("cameraMove".equals(ev.actionType) || "cameraZoom".equals(ev.actionType)) {
            sb.append(indent).append(ev.actionType).append(" {\n");
        } else if (isSceneWithoutTarget(ev)) {
            sb.append(indent).append("scene {\n");
        } else if ("event".equals(ev.actionType)) {
            sb.append(indent).append("event \"").append(ev.target).append("\" {\n");
        } else if ("property".equals(ev.actionType) && "__camera__".equals(ev.target)) {
            sb.append(indent).append("property {\n");
        } else {
            sb.append(indent).append(ev.actionType).append(" \"").append(ev.target).append("\" {\n");
        }

        for (Map.Entry<String, Object> entry : ev.props.entrySet()) {
            sb.append(indent).append("  ").append(entry.getKey()).append(": ")
              .append(formatPropValue(entry.getValue())).append("\n");
        }

        if (ev.duration > 0.0 && !"playAudio".equals(ev.actionType)) {
            sb.append(indent).append("  dur: ").append(formatNumber(ev.duration)).append("\n");
        }

        if (ev.interpolation != Easing.Interpolation.TWEEN) {
            sb.append(indent).append("  interp: ").append(ev.interpolation.name().toLowerCase(Locale.ROOT)).append("\n");
        }

        if (ev.interpolation == Easing.Interpolation.TWEEN
            && ev.easingSpec != null
            && ev.easingSpec.getType() != Easing.Type.LINEAR) {
            sb.append(indent).append("  easing: ").append(ev.easingSpec.toDslString()).append("\n");
        }

        sb.append(indent).append("}\n");
        return sb.toString();
    }

    // Keep local rig inputs exact. Rounding them before combining rotations and offsets
    // can make an untouched track look like a manual edit when it is reopened.
    private static String formatMetadataNumber(double v) {
        if (!Double.isFinite(v)) return "0";
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    private static String formatNumber(double v) {
        if (!Double.isFinite(v)) return "0";
        if (Math.abs(v - Math.round(v)) < 0.0000005) {
            return Long.toString(Math.round(v));
        }
        return String.format(Locale.ROOT, "%.6f", v)
            .replaceAll("0+$", "")
            .replaceAll("\\.$", "");
    }

    private static String formatPropValue(Object value) {
        if (value instanceof Number n) return formatNumber(n.doubleValue());
        if (value instanceof Boolean b) return b ? "true" : "false";
        if (value == null) return "\"\"";
        String text = value.toString().replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + text + "\"";
    }

    public static String exportIncremental(AnimationProject project) {
        if (project == null) return "timeline {\n}\n";

        Map<String, Map<PropertyType, Double>> snapshot = project.getInitialSnapshot();
        if (snapshot == null) return export(project);

        StringBuilder sb = new StringBuilder();
        sb.append("timeline {\n");

        List<TimelineEvent> events = collectEvents(project);
        events.sort(Comparator.comparingDouble(e -> e.startTime));

        List<TimelineEvent> filtered = new ArrayList<>();
        for (TimelineEvent ev : events) {
            boolean changed = false;
            Map<PropertyType, Double> initial = snapshot.get(ev.target);
            if (initial == null) { changed = true; }
            else {
                for (Map.Entry<String, Object> prop : ev.props.entrySet()) {
                    PropertyType pt = findPropertyByCode(prop.getKey());
                    if (pt != null && prop.getValue() instanceof Number n) {
                        Double initVal = initial.get(pt);
                        if (initVal == null || Math.abs(initVal - n.doubleValue()) > 0.001) {
                            changed = true;
                            break;
                        }
                    } else {
                        changed = true;
                        break;
                    }
                }
            }
            if (changed) filtered.add(ev);
        }

        appendScheduledEvents(sb, filtered, project.getTotalDurationMs(), simultaneous ->
            appendSimultaneousEvents(sb, simultaneous, "  "));

        sb.append("}\n");
        return sb.toString();
    }

    public static String exportAudioCues(AnimationProject project) {
        if (project == null) return "";
        List<AudioCue> cues = project.getAudioCues();
        if (cues.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (AudioCue cue : cues) {
            sb.append("at ").append(formatNumber(cue.getTimeMs())).append("ms: ");
            sb.append("play ").append(cue.getChannel()).append(" \"").append(cue.getAudioFile()).append("\"");
            if (cue.getVolume() < 1.0) {
                sb.append(" volume ").append(formatNumber(cue.getVolume()));
            }
            if (cue.isFadeIn() && cue.getFadeDurationMs() > 0) {
                sb.append(" fadein ").append(formatNumber(cue.getFadeDurationMs()));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private static PropertyType findPropertyByCode(String code) {
        for (PropertyType p : PropertyType.values()) {
            if (p.getCode().equals(code)) return p;
        }
        switch (code) {
            case "x": return PropertyType.X;
            case "y": return PropertyType.Y;
            case "z": return PropertyType.Z;
            case "ox": return PropertyType.PIVOT_X;
            case "oy": return PropertyType.PIVOT_Y;
            case "deg": return PropertyType.ROTATION;
            case "sx": return PropertyType.SCALE_X;
            case "sy": return PropertyType.SCALE_Y;
            case "mirror":
            case "mirrorX":
            case "flipX": return PropertyType.MIRROR_X;
            case "alpha": return PropertyType.ALPHA;
            case "visible":
            case "value": return PropertyType.VISIBILITY;
            default: return null;
        }
    }

    /**
     * Compact export: emits a single-line-per-event format for minimal file size.
     */
    public static String exportCompact(AnimationProject project) {
        if (project == null) return "timeline {}\n";

        StringBuilder sb = new StringBuilder();
        sb.append("timeline {\n");

        List<TimelineEvent> events = collectEvents(project);
        // Imported times are rounded. Comparing exact ones would put simultaneous events in another order afterwards.
        events.sort(Comparator.comparingDouble(e -> quantizeTime(e.startTime)));

        double currentTime = 0;
        for (TimelineEvent ev : events) {
            double time = quantizeTime(ev.startTime);
            if (time > currentTime + 0.0005) {
                sb.append("  wait ").append(formatNumber(time - currentTime)).append("\n");
                currentTime = time;
            }
            sb.append("  ").append(formatCompactEvent(ev)).append("\n");
        }
        double duration = Double.isFinite(project.getTotalDurationMs()) ? Math.max(0.0, project.getTotalDurationMs()) : 0.0;
        if (duration > currentTime + 0.0005) {
            sb.append("  wait ").append(formatNumber(duration - currentTime)).append("\n");
        }

        sb.append("}\n");
        return sb.toString();
    }

    /** Returns whether an event changes the background, for which the parser doesn't accept an empty target. */
    private static boolean isSceneWithoutTarget(TimelineEvent event) {
        return "scene".equalsIgnoreCase(event.actionType) && (event.target == null || event.target.isBlank());
    }

    private static String formatCompactEvent(TimelineEvent ev) {
        StringBuilder sb = new StringBuilder();
        if ("event".equals(ev.actionType)) {
            sb.append("event \"").append(ev.target).append("\"");
        } else if ("property".equals(ev.actionType) && "__camera__".equals(ev.target)) {
            sb.append("property");
        } else if ("cameraMove".equals(ev.actionType) || "cameraZoom".equals(ev.actionType) || isSceneWithoutTarget(ev)) {
            sb.append(ev.actionType);
        } else {
            sb.append(ev.actionType).append(" \"").append(ev.target).append("\"");
        }
        sb.append(" {");
        for (Map.Entry<String, Object> entry : ev.props.entrySet()) {
            sb.append(" ").append(entry.getKey()).append(":").append(formatPropValue(entry.getValue()));
        }
        if (ev.duration > 0.0 && !"playAudio".equals(ev.actionType)) {
            sb.append(" dur:").append(formatNumber(ev.duration));
        }
        if (ev.interpolation != Easing.Interpolation.TWEEN) {
            sb.append(" interp:").append(ev.interpolation.name().toLowerCase(Locale.ROOT));
        }
        if (ev.interpolation == Easing.Interpolation.TWEEN
            && ev.easingSpec != null
            && ev.easingSpec.getType() != com.jvn.core.animation.Easing.Type.LINEAR) {
            sb.append(" easing:").append(ev.easingSpec.toDslString());
        }
        sb.append(" }");
        return sb.toString();
    }

    private static class TimelineEvent {
        String actionType;
        String target;
        double startTime;
        double duration;
        EasingSpec easingSpec = EasingSpec.of(Easing.Type.LINEAR);
        Easing.Interpolation interpolation = Easing.Interpolation.TWEEN;
        Map<String, Object> props = new java.util.LinkedHashMap<>();
    }

    private static boolean hasAnyCustomKeys(EntityTrack track) {
        if (track == null) return false;
        return track.getAnimatedCustomProperties().iterator().hasNext();
    }

    private static double defaultCustomPropertyValue(String target, String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return 0.0;
        if ("__camera__".equals(target)) {
            var definition = com.jvn.core.graphics.Camera2D.getAnimatableProperty(propertyKey);
            return definition != null ? definition.getDefaultValue() : 0.0;
        }
        var definition = com.jvn.core.scene2d.Entity2D.getAnimatableProperty(propertyKey);
        return definition != null ? definition.getDefaultValue() : 0.0;
    }
}
