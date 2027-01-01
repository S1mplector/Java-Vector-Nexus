package com.jvn.editor.ui.actioneditor;

/**
 * A row of the timeline: the header of a target, its expressions or one of its properties. Made by {@link TimelineRows}.
 *
 * @param track keyframes of the target; {@code null} for a camera without any
 * @param selectionName name under which the target is selected
 * @param displayLabel text for the user
 * @param group whether the target is a group
 * @param runtimeCamera whether the target is the camera
 * @param property property of the row, or {@code null} for a header or expressions
 * @param expression whether the row shows expressions
 * @param y top edge on the canvas in pixels
 * @param height height in pixels
 */
record TimelineRow(EntityTrack track, String selectionName, String displayLabel, boolean group, boolean runtimeCamera,
                   PropertyType property, boolean expression, double y, double height) {

    /** Returns whether the row names a target and doesn't show anything of its animation. */
    boolean isHeader() {
        return property == null && !expression;
    }

    /** Returns the vertical middle of the row, where its keyframes are. */
    double centerY() {
        return y + height / 2;
    }

    /**
     * Returns the name under which the target's keyframes are stored. For the camera, this can be an entity whose track
     * has the camera's keyframes.
     */
    String storageName() {
        return track != null && track.getEntityName() != null && !track.getEntityName().isBlank()
            ? track.getEntityName() : selectionName;
    }
}
