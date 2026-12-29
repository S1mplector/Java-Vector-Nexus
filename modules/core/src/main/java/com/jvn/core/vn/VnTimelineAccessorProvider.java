package com.jvn.core.vn;

/**
 * Gives renderers access to what timelines have done to the characters of a story. A {@link VnInterop} that
 * plays timelines implements this, so that the renderer draws from the same entities that the timelines change.
 */
public interface VnTimelineAccessorProvider {
  /** Returns the accessor, or {@code null} if timelines aren't available. */
  VnCharacterSceneAccessor getTimelineAccessor();
}
