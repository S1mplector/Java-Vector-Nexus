package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/**
 * Writes an {@link AnimationProject} as lines of text, so that tests can compare two projects and a failure shows
 * what differs. It contains everything that a named or inline export promises to restore.
 *
 * <p>Keyframes and settings have all digits, because the comments in the code keep them exactly. Cues exist only in
 * the timeline itself: their times have three decimals and their numbers six, and cues at the same time have no
 * order.
 */
final class AnimationProjectText {
    private AnimationProjectText() {}

    /** Returns the description, one setting, track, property or cue in each line. */
    static List<String> describe(AnimationProject project) {
        List<String> lines = new ArrayList<>();
        lines.add("duration " + project.getTotalDurationMs() + ", playhead " + project.getPlayheadMs()
            + ", looping " + project.isLooping());
        if (project.hasLoopRegion()) lines.add("loop " + project.getLoopStartMs() + " to " + project.getLoopEndMs());
        lines.add("root groups " + project.getRootGroupNames() + ", root entities " + project.getRootEntityNames());
        for (EntityGroup group : project.getGroups()) {
            lines.add("group " + group.getName() + " in " + group.getParentGroupName()
                + ", layer " + group.getLayerOrder() + ", locked " + group.isLocked() + ", expanded " + group.isExpanded()
                + ", entities " + group.getChildEntityNames() + ", groups " + group.getChildGroupNames());
            addKeyframes(lines, "group " + group.getName(), group.getGroupTrack());
        }
        for (EntityTrack track : project.getTracks()) {
            lines.add("track " + track.getEntityName() + " in " + track.getParentGroupName()
                + ", layer " + track.getLayerOrder() + ", locked " + track.isLocked() + ", expanded " + track.isExpanded()
                + ", visible " + track.isVisible());
            addKeyframes(lines, "track " + track.getEntityName(), track);
        }
        project.getConstraintsView().forEach((entity, constraint) -> lines.add("constraint " + entity + " " + constraint));
        project.getOrbitAnchorsView().forEach((entity, anchor) ->
            lines.add("orbit " + entity + " " + anchor[0] + ", " + anchor[1]));
        project.getEntityAnchorsView().forEach((entity, anchors) -> anchors.values().forEach(anchor ->
            lines.add("anchor " + entity + " " + anchor.getName() + " " + anchor.getX() + ", " + anchor.getY()
                + ", relative " + anchor.isRelative())));
        lines.addAll(cues(project, true));
        return lines;
    }

    /**
     * Returns the audio and event cues.
     *
     * @param dialogue whether to include dialogue markers, which are only in the comments of the code
     */
    static List<String> cues(AnimationProject project, boolean dialogue) {
        List<String> lines = new ArrayList<>();
        for (AudioCue cue : project.getAudioCues()) {
            lines.add(String.format(Locale.ROOT, "audio at %.3f: %s on %s, volume %.5f, fade %.5f", cue.getTimeMs(),
                cue.getAudioFile(), cue.getChannel(), cue.getVolume(), cue.isFadeIn() ? cue.getFadeDurationMs() : 0));
        }
        for (EditorEventCue cue : project.getEditorEventCues()) {
            if (!dialogue && "dialogue_marker".equals(cue.getType())) continue;
            lines.add(String.format(Locale.ROOT, "event at %.3f: %s %s",
                cue.getTimeMs(), cue.getType(), new TreeMap<>(cue.getPayloadView())));
        }
        lines.sort(null);
        return lines;
    }

    private static void addKeyframes(List<String> lines, String owner, EntityTrack track) {
        for (PropertyType property : PropertyType.values()) {
            if (track.hasKeyframes(property)) lines.add(owner + " " + property + keyframes(track.getKeyframes(property)));
        }
        for (String key : track.getAnimatedCustomProperties()) {
            lines.add(owner + " '" + key + "'" + keyframes(track.getCustomKeyframes(key)));
        }
    }

    private static String keyframes(List<Keyframe> keyframes) {
        StringBuilder text = new StringBuilder();
        for (Keyframe keyframe : keyframes) {
            text.append("; ").append(keyframe.getTimeMs()).append(" = ").append(keyframe.getValue())
                .append(' ').append(keyframe.getEasingSpec().getType()).append(' ').append(keyframe.getInterpolation());
            if (keyframe.hasEasingParams()) text.append(' ').append(java.util.Arrays.toString(keyframe.getEasingParams()));
        }
        return text.toString();
    }
}
