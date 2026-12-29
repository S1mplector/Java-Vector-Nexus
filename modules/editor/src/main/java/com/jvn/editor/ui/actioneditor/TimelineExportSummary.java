package com.jvn.editor.ui.actioneditor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.jvn.core.animation.TimelineData;

/**
 * Size of a generated timeline export, shown to the user before it is registered or copied.
 * {@link PuppeteerExportReviewDialogs} displays it.
 *
 * @param commentLineCount lines of the code that start with {@code //}
 * @param actionLineCount all other lines of the code that aren't blank
 * @param trackCount number of tracks in the timeline data
 * @param actionCount number of keyframes, audio cues and event cues in the timeline data
 * @param durationMs length of the timeline in milliseconds
 * @param affectedEntityNames names of the animated entities, in the order of the tracks
 */
public record TimelineExportSummary(
    long commentLineCount,
    long actionLineCount,
    int trackCount,
    int actionCount,
    double durationMs,
    Set<String> affectedEntityNames
) {
    /** More lines of code than this count as a large export. */
    private static final int LARGE_LINE_THRESHOLD = 400;
    /** More keyframes and cues than this count as a large export. */
    private static final int LARGE_ACTION_THRESHOLD = 150;

    /** Returns the number of lines without the blank ones. */
    public long totalLineCount() {
        return commentLineCount + actionLineCount;
    }

    /** Returns whether the export is so large that the user should be told. */
    public boolean isLarge() {
        return totalLineCount() > LARGE_LINE_THRESHOLD || actionCount > LARGE_ACTION_THRESHOLD;
    }

    /**
     * Counts the lines of the code and the content of the data. The two can differ, for example because the
     * code has a line for each movement and the data has keyframes.
     *
     * @param project currently unused
     * @param generatedCode the exported code; {@code null} counts as empty
     * @param data the timeline as the game gets it; {@code null} counts as empty
     */
    public static TimelineExportSummary of(AnimationProject project, String generatedCode, TimelineData data) {
        long commentLines = 0;
        long actionLines = 0;
        if (generatedCode != null) {
            for (String rawLine : generatedCode.split("\n", -1)) {
                String line = rawLine.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("//")) {
                    commentLines++;
                } else {
                    actionLines++;
                }
            }
        }

        int trackCount = 0;
        int actionCount = 0;
        Set<String> affectedEntityNames = new LinkedHashSet<>();
        if (data != null) {
            List<TimelineData.Track> tracks = data.getTracks();
            trackCount = tracks.size();
            for (TimelineData.Track track : tracks) {
                if (!track.getEntityName().isBlank()) {
                    affectedEntityNames.add(track.getEntityName());
                }
                for (List<TimelineData.Keyframe> keyframes : track.getAllKeyframes().values()) {
                    actionCount += keyframes.size();
                }
                for (List<TimelineData.Keyframe> keyframes : track.getAllCustomKeyframes().values()) {
                    actionCount += keyframes.size();
                }
            }
            actionCount += data.getAudioCues().size();
            actionCount += data.getEventCues().size();
        }

        double durationMs = data != null ? data.getDurationMs() : 0.0;

        return new TimelineExportSummary(
            commentLines,
            actionLines,
            trackCount,
            actionCount,
            durationMs,
            affectedEntityNames
        );
    }
}
