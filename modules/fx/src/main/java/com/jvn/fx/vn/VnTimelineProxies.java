package com.jvn.fx.vn;

import com.jvn.core.animation.TimelineDrivenEntity;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.vn.VnCharacter;
import com.jvn.core.vn.VnCharacterSceneAccessor;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;

/** Reads where a timeline has moved a character or layer. Timeline entities hold offsets; other entities hold positions. */
final class VnTimelineProxies {
  private VnTimelineProxies() {}

  static double transformOriginX(VnCharacterLayers.LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 0.5;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginX(proxy)) {
      return group.pivotX();
    }
    return proxy.getOriginX();
  }

  static double transformOriginY(VnCharacterLayers.LayerTransformTarget target) {
    Entity2D proxy = target == null ? null : target.proxy();
    if (proxy == null) return 1.0;
    VnCharacter.LayerGroup group = target.group();
    if (group != null && group.hasPivot() && !hasAuthoredProxyOriginY(proxy)) {
      return group.pivotY();
    }
    return proxy.getOriginY();
  }

  static double timelineTransformOffsetX(Entity2D proxy, double defaultX) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? proxy.getX() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() - defaultX : 0.0;
  }

  static double timelineTransformOffsetY(Entity2D proxy, double defaultY) {
    if (proxy == null) return 0.0;
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? proxy.getY() : 0.0;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() - defaultY : 0.0;
  }

  static double timelineDrawX(Entity2D proxy, double defaultX) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() ? defaultX + proxy.getX() : defaultX;
    }
    return hasTimelinePosition(proxy) ? proxy.getX() : defaultX;
  }

  static double timelineDrawY(Entity2D proxy, double defaultY) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineY() ? defaultY + proxy.getY() : defaultY;
    }
    return hasTimelinePosition(proxy) ? proxy.getY() : defaultY;
  }

  static boolean hasTimelinePosition(Entity2D proxy) {
    if (proxy instanceof TimelineDrivenEntity driven) {
      return driven.hasTimelineX() || driven.hasTimelineY();
    }
    return proxy != null && (Math.abs(proxy.getX()) > 1e-6 || Math.abs(proxy.getY()) > 1e-6);
  }

  /** Applies the matrix that a timeline gave the entity, which counts from the entity's pivot. */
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

  private static boolean hasAuthoredProxyOriginX(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginX();
  }

  private static boolean hasAuthoredProxyOriginY(Entity2D proxy) {
    return proxy instanceof VnCharacterSceneAccessor.TimelineProxyEntity timelineProxy
        && timelineProxy.hasTimelineOriginY();
  }
}
