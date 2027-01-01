package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;

/**
 * Carries hand edits of exported code into the project restored from its metadata comments.
 *
 * <p>The comments still describe the timeline as it was exported. Exporting the restored project again shows
 * what the code looked like then, so every channel that now differs was edited and takes the code's keyframes.
 *
 * <p>Code written by an older version differs from a fresh export although nobody edited it. The project is
 * therefore exported in every {@link CodeExporter.Format}, and a channel counts as edited only if it matches
 * none of them. {@link CodeImporter} calls this as its last step.
 */
final class HandEditedTimeline {
    private static final Logger log = LoggerFactory.getLogger(HandEditedTimeline.class);
    private static final Pattern TIMELINE_BLOCK = Pattern.compile("\\btimeline\\b[^{\\n]*\\{");
    private static final Pattern GROUP_BLOCK = Pattern.compile("(?m)^\\s*\\[group\\s");
    /** Name under which code addresses the camera. */
    private static final String CAMERA = TimelinePanel.RUNTIME_CAMERA_TARGET;
    private static final double TIME_TOLERANCE_MS = 0.01;
    /** Largest error of a value that is written with six decimals. */
    private static final double WRITTEN_PRECISION = 0.0000005;
    /** Error of a movement, as a part of its range, if the parameters of its easing are rounded to four decimals. */
    private static final double ROUNDED_EASING_ERROR = 0.0005;

    /** One animated value of an entity: a built-in property, or a custom one when {@code property} is null. */
    private record Channel(TimelineData.Property property, String customKey) {}

    /**
     * How exact the numbers in the metadata comments are. Older versions rounded them, so the movement of a rig
     * that is calculated from them is slightly different from that in the code although nobody edited it.
     *
     * @param numbers whether keyframes, positions and sizes have all digits
     * @param easings whether the parameters of easings have all digits. Without easings with parameters, this is
     *     false and doesn't matter.
     */
    record Precision(boolean numbers, boolean easings) {}

    private HandEditedTimeline() {}

    /**
     * Updates a project whose scene snapshots are already set. Unedited code leaves it unchanged.
     *
     * <p>First the edited channels are replaced. Entities whose exported movement still differs afterwards
     * depend on a group, constraint or orbit anchor that adds to it; they are taken out of these, take all
     * their channels from the code, and this is logged. That can affect others, so it is repeated until
     * everything matches or was already taken out.
     *
     * @param project project restored from the comments
     * @param code the parsed code
     * @param source the code as text; without a {@code timeline} block nothing is compared
     * @param precision how exact the comments are; for rounded ones, small differences in rigs are tolerated
     */
    static void apply(AnimationProject project, TimelineData code, String source, Precision precision) {
        if (!TIMELINE_BLOCK.matcher(source).find()) return;
        boolean nested = GROUP_BLOCK.matcher(source).find();

        List<TimelineData> exported = exports(project, nested);
        if (Math.abs(code.getDurationMs() - exported.get(0).getDurationMs()) > TIME_TOLERANCE_MS) {
            project.setTotalDurationMs(Math.max(code.getDurationMs(), 100));
        }
        Map<String, Set<Channel>> edited = differences(project, code, exported, precision);
        if (edited.isEmpty()) return;
        edited.forEach((entity, channels) -> replaceChannels(project, code, entity, channels));

        // Code holds the final movement, including that of groups and constraints. Where those still change
        // the result, the entity has to leave them to move as written.
        Set<String> detached = new HashSet<>();
        while (true) {
            Map<String, Set<Channel>> remaining = differences(project, code, exports(project, nested), precision);
            remaining.keySet().removeIf(entity -> CAMERA.equals(entity) || project.getTrack(entity) == null
                || !detached.add(entity));
            if (remaining.isEmpty()) return;
            for (String entity : remaining.keySet()) {
                log.info("'{}' no longer follows its group, constraint or orbit anchor, because its code was edited", entity);
                project.removeEntityFromGroup(entity);
                project.removeConstraint(entity);
                project.removeOrbitAnchor(entity);
                Set<Channel> all = new LinkedHashSet<>(channelsOf(code.getTrack(entity)).keySet());
                all.addAll(channelsOf(project.getTrack(entity)));
                replaceChannels(project, code, entity, all);
            }
        }
    }

    /**
     * Returns the timelines that this version and older ones write for the project. The first is that of this
     * version.
     *
     * @param nested whether groups are written as {@code [group]} blocks, as in the code being compared
     */
    private static List<TimelineData> exports(AnimationProject project, boolean nested) {
        List<TimelineData> exports = new ArrayList<>();
        for (CodeExporter.Format format : CodeExporter.Format.values()) {
            exports.add(TimelineDataParser.parse(project.getName(), CodeExporter.export(project, nested, format)));
        }
        return exports;
    }

    /**
     * Returns the channels that differ from every export, by entity. Channels that exist on only one side
     * differ as well, which finds added and deleted animations.
     */
    private static Map<String, Set<Channel>> differences(
            AnimationProject project, TimelineData code, List<TimelineData> exported, Precision precision) {
        Set<String> entities = new LinkedHashSet<>();
        for (TimelineData.Track track : code.getTracks()) entities.add(track.getEntityName());
        for (TimelineData.Track track : exported.get(0).getTracks()) entities.add(track.getEntityName());

        Map<String, Set<Channel>> result = new LinkedHashMap<>();
        for (String entity : entities) {
            Map<Channel, List<TimelineData.Keyframe>> now = channelsOf(code.getTrack(entity));
            List<Map<Channel, List<TimelineData.Keyframe>>> before = new ArrayList<>();
            for (TimelineData export : exported) before.add(channelsOf(export.getTrack(entity)));
            Set<Channel> channels = new LinkedHashSet<>(now.keySet());
            before.forEach(export -> channels.addAll(export.keySet()));
            EntityTrack track = project.getTrack(entity);
            // Older exports rounded every input. Small errors can compound in a rig.
            boolean rig = (track != null && track.hasParent())
                || project.getConstraint(entity) != null || project.getOrbitAnchor(entity) != null;
            channels.removeIf(channel -> before.stream().anyMatch(export -> {
                List<TimelineData.Keyframe> exportedKeyframes = export.getOrDefault(channel, List.of());
                double easingError = precision.easings() ? 0
                    : roundedEasingError(project, track, channel, exportedKeyframes, rig);
                return same(now.getOrDefault(channel, List.of()), exportedKeyframes,
                    rig && !precision.numbers(), easingError);
            }));
            if (!channels.isEmpty()) result.put(entity, channels);
        }
        return result;
    }

    /** Returns the keyframes of a track in timeline code by channel. A missing track has none. */
    private static Map<Channel, List<TimelineData.Keyframe>> channelsOf(TimelineData.Track track) {
        Map<Channel, List<TimelineData.Keyframe>> channels = new LinkedHashMap<>();
        if (track == null) return channels;
        for (TimelineData.Property property : TimelineData.Property.values()) {
            if (track.hasKeyframes(property)) channels.put(new Channel(property, null), track.getKeyframes(property));
        }
        track.getAllCustomKeyframes().forEach((key, keyframes) -> {
            if (!keyframes.isEmpty()) channels.put(new Channel(null, key), keyframes);
        });
        return channels;
    }

    /** Returns the channels that are animated in a track of the project. */
    private static Set<Channel> channelsOf(EntityTrack track) {
        Set<Channel> channels = new LinkedHashSet<>();
        for (TimelineData.Property property : TimelineData.Property.values()) {
            if (track.hasKeyframes(CodeImporter.mapPropertyBack(property))) channels.add(new Channel(property, null));
        }
        for (PropertyType property : track.getAnimatedProperties()) {
            if (property.isTimelineCustomProperty()) channels.add(new Channel(null, property.getTimelineCustomKey()));
        }
        for (String key : track.getAnimatedCustomProperties()) channels.add(new Channel(null, key));
        return channels;
    }

    /**
     * Returns how much the values of an unedited channel can differ if the parameters of easings were rounded in the
     * comments. Only the movement of rigs, and positions that depend on an animated pivot, are calculated from
     * easings; other keyframes are written as they are, so that it is 0.
     *
     * @param track track of the entity; may be {@code null}
     * @param exported the channel's keyframes as calculated from the comments
     * @param rig whether a group, constraint or orbit anchor moves the entity
     */
    private static double roundedEasingError(AnimationProject project, EntityTrack track, Channel channel,
            List<TimelineData.Keyframe> exported, boolean rig) {
        PropertyType property = channel.property() != null ? CodeImporter.mapPropertyBack(channel.property()) : null;
        if (exported.isEmpty() || !(rig || PivotOffsets.applies(track, property))
            || !CodeExporter.hasEasingParameters(project)) return 0;
        var values = exported.stream().mapToDouble(TimelineData.Keyframe::getValue).summaryStatistics();
        return (values.getMax() - values.getMin()) * ROUNDED_EASING_ERROR;
    }

    /**
     * Returns whether two lists of keyframes are the same apart from rounding.
     *
     * @param roundedRig whether the values were computed from rounded numbers, which allows larger differences
     * @param easingError difference allowed because of rounded easings
     */
    private static boolean same(List<TimelineData.Keyframe> a, List<TimelineData.Keyframe> b,
            boolean roundedRig, double easingError) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            TimelineData.Keyframe left = a.get(i);
            TimelineData.Keyframe right = b.get(i);
            double tolerance = Math.max(easingError,
                roundedRig ? Math.max(0.0005, Math.abs(right.getValue()) * 0.00001) : WRITTEN_PRECISION);
            if (Math.abs(left.getTimeMs() - right.getTimeMs()) > TIME_TOLERANCE_MS
                || Math.abs(left.getValue() - right.getValue()) > tolerance
                || left.getInterpolation() != right.getInterpolation()
                || !Objects.equals(left.getEasingSpec().toDslString(), right.getEasingSpec().toDslString())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Replaces channels of an entity by the keyframes in the code. Channels that the code no longer has lose
     * their keyframes. Positions are converted from the code's form to that of the project, see
     * {@link #moveOffset} and {@link PivotOffsets}.
     */
    private static void replaceChannels(AnimationProject project, TimelineData code, String entity, Set<Channel> channels) {
        EntityTrack track = trackFor(project, entity);
        Map<Channel, List<TimelineData.Keyframe>> written = channelsOf(code.getTrack(entity));
        for (Channel channel : withPositionsOfPivots(channels, written)) {
            double offset = moveOffset(project, entity, channel.property());
            List<Keyframe> keyframes = new ArrayList<>();
            for (TimelineData.Keyframe keyframe : written.getOrDefault(channel, List.of())) {
                keyframes.add(new Keyframe(keyframe.getTimeMs(), keyframe.getValue() + offset,
                    keyframe.getEasingSpec(), keyframe.getInterpolation()));
            }
            PropertyType property = channel.property() != null
                ? CodeImporter.mapPropertyBack(channel.property())
                : PropertyType.fromTimelineCustomKey(channel.customKey());
            if (property != null) track.setKeyframes(property, keyframes);
            if (project.getSceneEntitySnapshot(entity) != null && PivotOffsets.applies(track, property)) {
                EntityTrack moved = track.copy();
                track.setKeyframes(property, PivotOffsets.fit(moved, property, keyframes, time ->
                    moved.getValueAt(property, time) + PivotOffsets.at(project, entity, property, time)));
            }
            if (channel.customKey() != null) {
                track.setCustomKeyframes(channel.customKey(), property == null ? keyframes : List.of());
            }
        }
    }

    /**
     * Adds the written positions to edited pivots, because a position in the project depends on the pivot. The
     * positions come last, so that the pivots are already replaced.
     */
    private static Set<Channel> withPositionsOfPivots(
            Set<Channel> channels, Map<Channel, List<TimelineData.Keyframe>> written) {
        Channel x = new Channel(TimelineData.Property.X, null);
        Channel y = new Channel(TimelineData.Property.Y, null);
        Set<Channel> positions = new LinkedHashSet<>();
        if (channels.contains(x) || (written.containsKey(x)
            && channels.contains(new Channel(TimelineData.Property.PIVOT_X, null)))) positions.add(x);
        if (channels.contains(y) || (written.containsKey(y)
            && channels.contains(new Channel(TimelineData.Property.PIVOT_Y, null)))) positions.add(y);
        Set<Channel> ordered = new LinkedHashSet<>(channels);
        ordered.removeAll(positions);
        ordered.addAll(positions);
        return ordered;
    }

    /**
     * Returns the track that the code's name for an entity means. The camera is any track with camera
     * keyframes, and a name without a track can be a group. Otherwise the entity's track is returned, and
     * created if needed.
     */
    private static EntityTrack trackFor(AnimationProject project, String entity) {
        if (CAMERA.equals(entity)) {
            for (EntityTrack track : project.getTracks()) {
                if (track.hasKeyframes(PropertyType.CAMERA_X) || track.hasKeyframes(PropertyType.CAMERA_Y)
                    || track.hasKeyframes(PropertyType.CAMERA_ZOOM)) {
                    return track;
                }
            }
        }
        EntityGroup group = project.getTrack(entity) == null ? project.getGroup(entity) : null;
        return group != null ? group.getGroupTrack() : project.getOrCreateTrack(entity);
    }

    /**
     * Returns what has to be added to a position in the code. Code moves an entity relative to its place in the
     * scene; the project stores positions on the stage. It is 0 for other properties and for entities that
     * aren't in the scene.
     */
    private static double moveOffset(AnimationProject project, String entity, TimelineData.Property property) {
        AnimationProject.SceneEntitySnapshot snapshot = project.getSceneEntitySnapshot(entity);
        if (snapshot == null) return 0.0;
        if (property == TimelineData.Property.X) return snapshot.runtimeBaseX();
        return property == TimelineData.Property.Y ? snapshot.runtimeBaseY() : 0.0;
    }
}
