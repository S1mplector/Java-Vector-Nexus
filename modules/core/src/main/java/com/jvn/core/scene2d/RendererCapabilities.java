package com.jvn.core.scene2d;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** Immutable description of the optional features exposed by a renderer. */
public final class RendererCapabilities {
  private final String rendererName;
  private final Set<RenderFeature> supportedFeatures;
  private final Set<RenderBlendMode> supportedBlendModes;

  /** Copies both sets. Without any blend modes, normal blending is assumed. */
  private RendererCapabilities(
      String rendererName,
      Set<RenderFeature> supportedFeatures,
      Set<RenderBlendMode> supportedBlendModes
  ) {
    this.rendererName = Objects.requireNonNull(rendererName, "rendererName");
    this.supportedFeatures = Collections.unmodifiableSet(
        supportedFeatures.isEmpty()
            ? EnumSet.noneOf(RenderFeature.class)
            : EnumSet.copyOf(supportedFeatures));
    this.supportedBlendModes = Collections.unmodifiableSet(
        supportedBlendModes.isEmpty()
            ? EnumSet.of(RenderBlendMode.NORMAL)
            : EnumSet.copyOf(supportedBlendModes));
  }

  /** Returns the capabilities of a renderer without optional features. It only supports normal blending. */
  public static RendererCapabilities baseline(String rendererName) {
    return new RendererCapabilities(
        rendererName,
        EnumSet.noneOf(RenderFeature.class),
        EnumSet.of(RenderBlendMode.NORMAL));
  }

  /**
   * Returns the capabilities of a renderer with these features and normal blending only.
   *
   * @param rendererName name for messages
   * @param features the optional features; {@code null} means none
   */
  public static RendererCapabilities of(String rendererName, RenderFeature... features) {
    EnumSet<RenderFeature> supported = EnumSet.noneOf(RenderFeature.class);
    if (features != null) Collections.addAll(supported, features);
    return new RendererCapabilities(rendererName, supported, EnumSet.of(RenderBlendMode.NORMAL));
  }

  /** Returns a copy that supports these blend modes and normal blending. They replace the previous modes. */
  public RendererCapabilities withBlendModes(RenderBlendMode... modes) {
    EnumSet<RenderFeature> features = supportedFeatures.isEmpty()
        ? EnumSet.noneOf(RenderFeature.class)
        : EnumSet.copyOf(supportedFeatures);
    EnumSet<RenderBlendMode> blends = EnumSet.of(RenderBlendMode.NORMAL);
    if (modes != null) Collections.addAll(blends, modes);
    if (blends.size() > 1) features.add(RenderFeature.BLEND_MODES);
    return new RendererCapabilities(rendererName, features, blends);
  }

  /** Returns the name of the renderer. */
  public String rendererName() {
    return rendererName;
  }

  /** Returns the optional features that the renderer has. */
  public Set<RenderFeature> supportedFeatures() {
    return supportedFeatures;
  }

  /** Returns the blend modes that the renderer has. */
  public Set<RenderBlendMode> supportedBlendModes() { return supportedBlendModes; }

  /** Returns whether the renderer has a blend mode. */
  public boolean supportsBlendMode(RenderBlendMode mode) {
    return supportedBlendModes.contains(Objects.requireNonNull(mode, "mode"));
  }

  /**
   * Checks that a blend mode is supported.
   *
   * @throws UnsupportedOperationException if it isn't
   */
  public void requireBlendMode(RenderBlendMode mode) {
    if (!supportsBlendMode(mode)) {
      throw new UnsupportedOperationException(
          "Renderer '" + rendererName + "' does not support blend mode " + mode);
    }
  }

  /** Returns whether the renderer has an optional feature. */
  public boolean supports(RenderFeature feature) {
    return supportedFeatures.contains(Objects.requireNonNull(feature, "feature"));
  }

  /** Returns whether the renderer has all of these features. {@code null} counts as none. */
  public boolean supportsAll(RenderFeature... features) {
    if (features == null) return true;
    for (RenderFeature feature : features) {
      if (!supports(feature)) return false;
    }
    return true;
  }

  /**
   * Checks that a feature is supported.
   *
   * @throws UnsupportedOperationException if it isn't
   */
  public void require(RenderFeature feature) {
    if (!supports(feature)) {
      throw new UnsupportedOperationException(
          "Renderer '" + rendererName + "' does not support " + feature);
    }
  }

  /**
   * Checks that all these features are supported.
   *
   * @throws UnsupportedOperationException if one isn't
   */
  public void requireAll(RenderFeature... features) {
    if (features == null) return;
    for (RenderFeature feature : features) require(feature);
  }

  @Override
  public String toString() {
    return rendererName + supportedFeatures + " blendModes=" + supportedBlendModes;
  }
}
