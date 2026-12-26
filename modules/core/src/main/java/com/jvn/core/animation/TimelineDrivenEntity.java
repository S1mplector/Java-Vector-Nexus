package com.jvn.core.animation;

/**
 * Optional marker for scene entities that need to know which position axes were
 * explicitly driven by a timeline frame.
 */
public interface TimelineDrivenEntity {
    /**
     * Applies a position from the timeline.
     *
     * @param hasX whether the timeline drives the horizontal axis; if not, {@code x} is not to be treated as
     *     animated
     * @param hasY the same for the vertical axis
     */
    void setTimelinePosition(double x, double y, boolean hasX, boolean hasY);
    /** Returns whether the timeline drives the horizontal position. */
    boolean hasTimelineX();
    /** Returns whether the timeline drives the vertical position. */
    boolean hasTimelineY();
}
