package com.jvn.fx.vn;

import com.jvn.core.animation.TimelineDrivenEntity;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;

/**
 * Reads where a timeline has moved a character or layer.
 *
 * <p>The entities that timelines change come in two kinds. A {@link TimelineDrivenEntity} knows which of its
 * values a timeline has set, and holds distances from the normal place. Any other entity holds positions in the
 * scene, and counts as moved when it isn't at 0, 0. The methods here hide this difference.
 */
final class VnTimelineProxies {
  private VnTimelineProxies() {}

  /**
   * Returns the horizontal point around which a layer rotates and scales, as a fraction of its width. A pivot
   * that the timeline sets comes first, then that of the group, then the default of the entity.
   *
   * @param target entity of the layer or group; without one, the result is the center
   */
  static double transformOriginX(VnCharacterLayers.LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 0.5;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginX(proxy)) {
      return group.pivotX();
    }
    return proxy.getOriginX();
  }

  /**
   * Returns the vertical point around which a layer rotates and scales, as a fraction of its height. The order
   * is the same as for {@link #transformOriginX}.
   *
   * @param target entity of the layer or group; without one, the result is the bottom edge
   */
  static double transformOriginY(VnCharacterLayers.LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 1.0;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginY(proxy)) {
      return group.pivotY();
    }
    return proxy.getOriginY();
  }

  /**
   * Returns how far a timeline moved a layer or group horizontally from its normal place.
   *
   * @param proxy entity of the layer or group, or {@code null} for no movement
   * @param defaultX normal left edge in scene pixels
   * @return distance in pixels, 0 if no timeline sets the position
   */
  static double timelineTransformOffsetX(Entity2D proxy, double defaultX) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? proxy.getX() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() - defaultX : 0.0;
  }

  /**
   * Returns how far a timeline moved a layer or group vertically from its normal place.
   *
   * @param proxy entity of the layer or group, or {@code null} for no movement
   * @param defaultY normal top edge in scene pixels
   * @return distance in pixels, 0 if no timeline sets the position
   */
  static double timelineTransformOffsetY(Entity2D proxy, double defaultY) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? proxy.getY() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() - defaultY : 0.0;
  }

  /**
   * Returns the left edge at which a timeline puts a whole character.
   *
   * @param proxy entity of the character; may be {@code null}
   * @param defaultX normal left edge in scene pixels, used if no timeline sets the position
   */
  static double timelineDrawX(Entity2D proxy, double defaultX) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? defaultX + proxy.getX() : defaultX;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() : defaultX;
  }

  /**
   * Returns the top edge at which a timeline puts a whole character.
   *
   * @param proxy entity of the character; may be {@code null}
   * @param defaultY normal top edge in scene pixels, used if no timeline sets the position
   */
  static double timelineDrawY(Entity2D proxy, double defaultY) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? defaultY + proxy.getY() : defaultY;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() : defaultY;
  }

  /**
   * Returns whether a timeline sets the position of an entity in at least one direction.
   *
   * @param proxy entity to check, or {@code null} for {@code false}
   */
  static boolean hasTimelinePosition(Entity2D proxy) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() || driven.hasTimelineY();
    }
    return proxy != null && (Math.abs(proxy.getX()) > 1e-6 || Math.abs(proxy.getY()) > 1e-6);
  }

  /**
   * Applies the matrix that a timeline gave the entity, which counts from the entity's pivot. Without one,
   * nothing changes.
   *
   * @param gc context whose transformation is changed; the caller saves and restores it
   * @param entity entity that may have a matrix
   */
  static void applyMatrix(GraphicsContext gc, Entity2D entity) {
    if (!entity.hasSupplementalTransform()) return;
    gc.transform(entity.getMatrixMxx(), entity.getMatrixMyx(), entity.getMatrixMxy(), entity.getMatrixMyy(),
        entity.getMatrixTx(), entity.getMatrixTy());
  }

  /**
   * How far a timeline moved a layer in front of its character. Its own depth counts before that of its groups, and
   * an inner group before an outer one.
   *
   * @param transforms the layer's entities, with the outermost group first
   */
  static double depthOffset(List<VnCharacterLayers.LayerTransformTarget> transforms) {
    for (int i = transforms.size() - 1; i >= 0; i--) {
      if (transforms.get(i).proxy() instanceof VnCharacterSceneAccessor.TimelineProxyEntity proxy
          && proxy.getDepthOffset() != 0.0) {
        return proxy.getDepthOffset();
      }
    }
    return 0.0;
  }

  /** Returns whether the timeline itself sets the horizontal pivot, rather than the entity having its default. */
  private static boolean hasAuthoredProxyOriginX(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginX();
  }

  /** Returns whether the timeline itself sets the vertical pivot, rather than the entity having its default. */
  private static boolean hasAuthoredProxyOriginY(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginY();
  }
}
