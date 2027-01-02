package com.jvn.editor.ui.actioneditor;

import com.jvn.core.animation.PuppeteerMotifExpander;
import com.jvn.core.animation.TimelineData;
import com.jvn.core.animation.TimelineDataParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads timeline code in which older versions of {@link CodeExporter} wrote the members of groups one after another.
 *
 * <p>With nested groups switched on, those versions gave every {@code [group]} and {@code [character]} block its own
 * waits, as if each began at the start of the timeline. The markers mean nothing to the game, which therefore plays
 * the second member only when the first one has finished, and cues after all of them. Opening such code as the game
 * reads it would move the cues and lengthen the animation, each time a bit more. This class reads it as it was meant.
 *
 * <p>The current exporter writes waits only between the blocks. Such code, and code without groups, is read exactly
 * like in the game.
 */
final class SequentialGroupBlocks {
    private SequentialGroupBlocks() {}

    /**
     * Parses timeline code like {@link TimelineDataParser#parse}, but starts again at 0 with each block if the blocks
     * have waits of their own.
     *
     * @param name name of the timeline
     * @param code timeline code, with or without comments and the {@code timeline} block around it
     */
    static TimelineData parse(String name, String code) {
        List<String> blocks = blocksWithWaits(code);
        if (blocks.isEmpty()) return TimelineDataParser.parse(name, code);

        List<TimelineData> parts = new ArrayList<>();
        for (String block : blocks) parts.add(TimelineDataParser.parse(name, block));
        TimelineData merged = new TimelineData(name,
            parts.stream().mapToDouble(TimelineData::getDurationMs).max().orElse(0));
        for (TimelineData part : parts) {
            for (TimelineData.Track track : part.getTracks()) addTrack(merged, track);
            part.getAudioCues().forEach(merged::addAudioCue);
            part.getEventCues().forEach(merged::addEventCue);
        }
        return merged;
    }

    /**
     * Divides the code at the markers of groups and characters.
     *
     * @return the code between the markers, or an empty list if no block has a wait inside
     */
    private static List<String> blocksWithWaits(String code) {
        if (!code.contains("[group ")) return List.of();
        List<String> blocks = new ArrayList<>();
        StringBuilder block = new StringBuilder();
        int depth = 0;
        boolean waits = false;
        for (String line : PuppeteerMotifExpander.expand(code).split("\\r?\\n")) {
            String text = line.trim();
            boolean opens = text.startsWith("[group ") || text.startsWith("[character ");
            boolean closes = text.equals("[/group]") || text.equals("[/character]");
            if (opens || closes) {
                depth += opens ? 1 : -1;
                blocks.add(block.toString());
                block.setLength(0);
            } else {
                waits |= depth > 0 && text.startsWith("wait ");
                block.append(line).append('\n');
            }
        }
        blocks.add(block.toString());
        return waits ? blocks : List.of();
    }

    /** Adds a track, or its keyframes if there already is one for the entity. */
    private static void addTrack(TimelineData data, TimelineData.Track track) {
        TimelineData.Track existing = data.getTrack(track.getEntityName());
        if (existing == null) {
            data.addTrack(track);
            return;
        }
        for (Map.Entry<TimelineData.Property, List<TimelineData.Keyframe>> entry : track.getAllKeyframes().entrySet()) {
            entry.getValue().forEach(keyframe -> existing.addKeyframe(entry.getKey(), keyframe));
        }
        for (Map.Entry<String, List<TimelineData.Keyframe>> entry : track.getAllCustomKeyframes().entrySet()) {
            entry.getValue().forEach(keyframe -> existing.addCustomKeyframe(entry.getKey(), keyframe));
        }
    }
}
