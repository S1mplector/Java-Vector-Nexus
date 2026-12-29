package com.jvn.core.scene2d;

import com.jvn.core.math.Aabb2;
import com.jvn.core.math.Capsule2;
import com.jvn.core.math.Circle;
import com.jvn.core.math.Polygon2;
import com.jvn.core.math.Rect;
import com.jvn.core.math.Segment2;
import com.jvn.core.math.Shape2D;
import java.util.List;

/**
 * Draws 2D content on whatever surface the platform has. Scenes and entities use only this interface, so they
 * don't depend on JavaFX or Swing.
 *
 * <p>Every backend draws rectangles, circles, lines, images and single lines of text, and has a stack of
 * drawing states. Everything else is optional: {@link #getCapabilities()} tells what a backend supports.
 * Calling an optional method that takes text or numbers on a backend without it does nothing, except for one
 * warning in the log. The variants that take an enum, and those for offscreen surfaces, throw an
 * {@link UnsupportedOperationException} instead.
 *
 * <p>Color channels and opacities go from 0 to 1, positions are in logical pixels, and the vertical axis points
 * down.
 *
 * <p>{@link #push()} and {@link #pop()} save and restore the state. {@link Scene2DBase} puts them around each
 * entity, so an entity can change the state freely.
 */
public interface Blitter2D {

  /** Describe optional operations implemented by this backend. */
  default RendererCapabilities getCapabilities() {
    return RendererCapabilities.baseline(getClass().getSimpleName());
  }

  /** Returns whether this renderer has an optional feature. */
  default boolean supports(RenderFeature feature) {
    return getCapabilities().supports(feature);
  }

  /**
   * Checks that this renderer has an optional feature.
   *
   * @throws UnsupportedOperationException if it doesn't
   */
  default void require(RenderFeature feature) {
    getCapabilities().require(feature);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Canvas clearing
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Clear the entire canvas to a solid colour.
   *
   * @param r red   [0.0, 1.0]
   * @param g green [0.0, 1.0]
   * @param b blue  [0.0, 1.0]
   * @param a alpha [0.0, 1.0]
   */
  void clear(double r, double g, double b, double a);

  // ──────────────────────────────────────────────────────────────────────────
  //  Render state
  // ──────────────────────────────────────────────────────────────────────────

  /** Set the fill colour used by subsequent {@code fill*} calls. */
  void setFill(double r, double g, double b, double a);

  /** Set the stroke colour used by subsequent {@code stroke*} / {@code drawLine} calls. */
  void setStroke(double r, double g, double b, double a);

  /** Set the stroke line width in pixels. */
  void setStrokeWidth(double w);

  /**
   * Sets the opacity of everything that is drawn from now on. It replaces the previous global opacity, and the
   * alpha of a fill or stroke color is multiplied by it.
   *
   * @param a opacity, 0 through 1
   */
  void setGlobalAlpha(double a);

  /**
   * Set the font used by {@link #drawText} and {@link #measureTextWidth}.
   *
   * @param family font family name (e.g. "Arial", "Noto Sans")
   * @param size   font size in logical pixels
   * @param bold   whether to use bold weight
   */
  void setFont(String family, double size, boolean bold);

  // ──────────────────────────────────────────────────────────────────────────
  //  Transform stack
  // ──────────────────────────────────────────────────────────────────────────

  /** Save the current transform and render state onto the stack. */
  void push();

  /** Restore the most recently saved transform and render state from the stack. */
  void pop();

  /** Apply a translation to the current transform. */
  void translate(double x, double y);

  /** Apply a clockwise rotation (in degrees) to the current transform. */
  void rotateDeg(double degrees);

  /** Apply a non-uniform scale to the current transform. */
  void scale(double sx, double sy);

  /**
   * Multiply the current transform by an arbitrary affine matrix.
   *
   * <p>The parameters follow the conventional 2x3 layout:
   * <pre>
   * [ mxx mxy tx ]
   * [ myx myy ty ]
   * </pre>
   */
  default void transform(double mxx, double myx, double mxy, double myy, double tx, double ty) {
    RenderDiagnostics.unsupported(this, RenderFeature.AFFINE_TRANSFORM, "transform");
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Shape primitives
  // ──────────────────────────────────────────────────────────────────────────

  /** Fill an axis-aligned rectangle with the current fill colour. */
  void fillRect(double x, double y, double w, double h);

  /** Stroke the outline of an axis-aligned rectangle. */
  void strokeRect(double x, double y, double w, double h);

  /** Fill a circle centred at {@code (cx, cy)} with the given radius. */
  void fillCircle(double cx, double cy, double radius);

  /** Stroke the outline of a circle centred at {@code (cx, cy)}. */
  void strokeCircle(double cx, double cy, double radius);

  /** Draw a line from {@code (x1, y1)} to {@code (x2, y2)} using the current stroke. */
  void drawLine(double x1, double y1, double x2, double y2);

  /** Draws a line segment with the current stroke. Does nothing for {@code null}. */
  default void drawSegment(Segment2 segment) {
    if (segment == null) return;
    drawLine(segment.x1, segment.y1, segment.x2, segment.y2);
  }

  /** Fills a shape by calling the method for its type. Shapes of other types, and {@code null}, are ignored. */
  default void fillShape(Shape2D shape) {
    if (shape == null) return;
    if (shape instanceof Rect r) {
      fillRect(r.x, r.y, r.w, r.h);
    } else if (shape instanceof Aabb2 aabb) {
      fillRect(aabb.minX, aabb.minY, aabb.width(), aabb.height());
    } else if (shape instanceof Circle c) {
      fillCircle(c.x, c.y, c.r);
    } else if (shape instanceof Polygon2 p) {
      fillPolygon(p.toArray());
    } else if (shape instanceof Capsule2 capsule) {
      fillCapsule(capsule);
    }
  }

  /**
   * Draws the outline of a shape by calling the method for its type. Shapes of other types, and {@code null},
   * are ignored.
   */
  default void strokeShape(Shape2D shape) {
    if (shape == null) return;
    if (shape instanceof Rect r) {
      strokeRect(r.x, r.y, r.w, r.h);
    } else if (shape instanceof Aabb2 aabb) {
      strokeRect(aabb.minX, aabb.minY, aabb.width(), aabb.height());
    } else if (shape instanceof Circle c) {
      strokeCircle(c.x, c.y, c.r);
    } else if (shape instanceof Polygon2 p) {
      strokePolygon(p.toArray());
    } else if (shape instanceof Capsule2 capsule) {
      strokeCapsule(capsule);
    }
  }

  /**
   * Fills a capsule. This default draws a thick line with round ends, so it uses the color of the stroke
   * instead of the fill, and the ends are flat if the backend can't round them. The JavaFX, Swing and web
   * backends have their own version.
   */
  default void fillCapsule(Capsule2 capsule) {
    if (capsule == null) return;
    push();
    setStrokeWidth(capsule.r * 2.0);
    setStrokeCap("round");
    drawLine(capsule.x1, capsule.y1, capsule.x2, capsule.y2);
    pop();
  }

  /**
   * Draws the outline of a capsule as two lines and two full circles, so the inner halves of the circles are
   * visible too.
   */
  default void strokeCapsule(Capsule2 capsule) {
    if (capsule == null) return;
    double dx = capsule.x2 - capsule.x1;
    double dy = capsule.y2 - capsule.y1;
    double len = Math.hypot(dx, dy);
    if (len == 0.0) {
      strokeCircle(capsule.x1, capsule.y1, capsule.r);
      return;
    }
    double nx = -dy / len * capsule.r;
    double ny = dx / len * capsule.r;
    drawLine(capsule.x1 + nx, capsule.y1 + ny, capsule.x2 + nx, capsule.y2 + ny);
    drawLine(capsule.x1 - nx, capsule.y1 - ny, capsule.x2 - nx, capsule.y2 - ny);
    strokeCircle(capsule.x1, capsule.y1, capsule.r);
    strokeCircle(capsule.x2, capsule.y2, capsule.r);
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Image drawing
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Draw an entire image at the given position and size.
   *
   * @param classpath asset path (classpath or filesystem, resolved by the backend)
   * @param x         destination X
   * @param y         destination Y
   * @param w         destination width
   * @param h         destination height
   */
  void drawImage(String classpath, double x, double y, double w, double h);

  /**
   * Draw a rectangular sub-region of an image (sprite-sheet / atlas slice).
   *
   * @param classpath asset path
   * @param sx source X within the image
   * @param sy source Y within the image
   * @param sw source width
   * @param sh source height
   * @param dx destination X
   * @param dy destination Y
   * @param dw destination width
   * @param dh destination height
   */
  void drawImageRegion(String classpath, double sx, double sy, double sw, double sh,
                       double dx, double dy, double dw, double dh);

  // ──────────────────────────────────────────────────────────────────────────
  //  Text
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Draw a single line of text at the given position.
   *
   * @param text the string to draw
   * @param x    baseline X
   * @param y    baseline Y
   * @param size font size in logical pixels
   * @param bold whether to use bold weight
   */
  void drawText(String text, double x, double y, double size, boolean bold);

  /**
   * Measure the pixel width of a string without drawing it.
   *
   * @param text the string to measure
   * @param size font size in logical pixels
   * @param bold whether bold weight is used
   * @return width in logical pixels
   */
  double measureTextWidth(String text, double size, boolean bold);

  /**
   * Measures a line of text without changing the current font. The default assumes that 80% of the font size
   * lie above the baseline and 20% below; backends that know the font return its real measurements.
   *
   * @param text the text
   * @param family font family
   * @param size font size in logical pixels
   * @param bold whether the text is bold
   */
  default TextFontMetrics2D measureTextMetrics(
      String text,
      String family,
      double size,
      boolean bold
  ) {
    push();
    try {
      setFont(family, size, bold);
      double width = measureTextWidth(text, size, bold);
      return new TextFontMetrics2D(width, size * 0.8, size * 0.2, 0.0);
    } finally {
      pop();
    }
  }

  /**
   * Returns the first available font of a list, or {@code SansSerif} if there is none.
   *
   * @param candidates font families in order of preference; may be {@code null}
   */
  default String resolveFontFamily(List<String> candidates) {
    if (candidates != null) {
      for (String candidate : candidates) {
        if (candidate != null && !candidate.isBlank() && isFontAvailable(candidate)) return candidate;
      }
    }
    return "SansSerif";
  }

  /**
   * Returns whether a font is installed. The default accepts every name that isn't blank, so backends that know
   * the installed fonts override it.
   */
  default boolean isFontAvailable(String family) {
    return family != null && !family.isBlank();
  }

  /** Breaks and positions text for drawing, measured with this renderer's fonts. */
  default TextLayout2D layoutText(TextLayoutRequest request) {
    return TextLayoutEngine.layout(this, request);
  }

  /**
   * Draws text that was laid out before. Runs without a color of their own use the current fill.
   *
   * @param layout result of {@link #layoutText}; {@code null} draws nothing
   * @param x left edge of the layout
   * @param y top edge of the layout
   */
  default void drawTextLayout(TextLayout2D layout, double x, double y) {
    if (layout == null) return;
    push();
    try {
      for (TextLayoutLine line : layout.lines()) {
        for (TextLayoutRun run : line.runs()) {
          TextStyle2D style = run.style();
          setFont(style.fontFamilies().get(0), style.size(), style.bold());
          TextColor2D color = style.color();
          if (!color.inherited()) setFill(color.red(), color.green(), color.blue(), color.alpha());
          drawText(run.text(), x + run.x(), y + line.baseline(), style.size(), style.bold());
        }
      }
    } finally {
      pop();
    }
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: vector path API (default no-op for basic backends)
  // ──────────────────────────────────────────────────────────────────────────

  /** Begin a new vector path. */
  default void beginPath() { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "beginPath"); }

  /** Move the pen to {@code (x, y)} without drawing. */
  default void moveTo(double x, double y) { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "moveTo"); }

  /** Add a line segment from the current pen position to {@code (x, y)}. */
  default void lineTo(double x, double y) { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "lineTo"); }

  /** Close the current sub-path by connecting back to the first point. */
  default void closePath() { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "closePath"); }

  /** Fill the current path with the current fill colour. */
  default void fillPath() { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "fillPath"); }

  /** Stroke the current path outline. */
  default void strokePath() { RenderDiagnostics.unsupported(this, RenderFeature.VECTOR_PATHS, "strokePath"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: advanced stroke settings
  // ──────────────────────────────────────────────────────────────────────────

  /** Set the line cap style (e.g. "butt", "round", "square"). */
  default void setStrokeCap(String cap) { RenderDiagnostics.unsupported(this, RenderFeature.ADVANCED_STROKE, "setStrokeCap"); }

  /**
   * Sets how the ends of lines are drawn.
   *
   * @throws UnsupportedOperationException if the renderer has no {@link RenderFeature#ADVANCED_STROKE}
   */
  default void setStrokeCap(StrokeCap cap) {
    require(RenderFeature.ADVANCED_STROKE);
    setStrokeCap(cap.apiName());
  }

  /** Set the line join style (e.g. "miter", "round", "bevel"). */
  default void setStrokeJoin(String join) { RenderDiagnostics.unsupported(this, RenderFeature.ADVANCED_STROKE, "setStrokeJoin"); }

  /**
   * Sets how the corners of lines are drawn.
   *
   * @throws UnsupportedOperationException if the renderer has no {@link RenderFeature#ADVANCED_STROKE}
   */
  default void setStrokeJoin(StrokeJoin join) {
    require(RenderFeature.ADVANCED_STROKE);
    setStrokeJoin(join.apiName());
  }

  /** Set the miter limit for miter joins. */
  default void setMiterLimit(double limit) { RenderDiagnostics.unsupported(this, RenderFeature.ADVANCED_STROKE, "setMiterLimit"); }

  /**
   * Set a dash pattern for stroked lines.
   *
   * @param dashes array of on/off lengths
   * @param phase  initial offset into the dash pattern
   */
  default void setDash(double[] dashes, double phase) { RenderDiagnostics.unsupported(this, RenderFeature.ADVANCED_STROKE, "setDash"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: clipping
  // ──────────────────────────────────────────────────────────────────────────

  /** Set an axis-aligned rectangular clip region. Drawing outside is suppressed. */
  default void setClipRect(double x, double y, double w, double h) { RenderDiagnostics.unsupported(this, RenderFeature.RECTANGULAR_CLIP, "setClipRect"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: polygon helpers
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Fill a polygon defined by alternating x/y coordinates.
   *
   * @param xy flattened array {@code [x0, y0, x1, y1, ...]}
   */
  default void fillPolygon(double[] xy) { RenderDiagnostics.unsupported(this, RenderFeature.POLYGONS, "fillPolygon"); }

  /**
   * Stroke a polygon outline defined by alternating x/y coordinates.
   *
   * @param xy flattened array {@code [x0, y0, x1, y1, ...]}
   */
  default void strokePolygon(double[] xy) { RenderDiagnostics.unsupported(this, RenderFeature.POLYGONS, "strokePolygon"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: arc helpers (degrees)
  // ──────────────────────────────────────────────────────────────────────────

  /** Fill an arc (pie-slice) centred at {@code (cx, cy)}. Angles in degrees. */
  default void fillArc(double cx, double cy, double r, double startDeg, double sweepDeg) { RenderDiagnostics.unsupported(this, RenderFeature.ARCS, "fillArc"); }

  /** Stroke an arc outline. Angles in degrees. */
  default void strokeArc(double cx, double cy, double r, double startDeg, double sweepDeg) { RenderDiagnostics.unsupported(this, RenderFeature.ARCS, "strokeArc"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: gradient fills
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Set a linear gradient as the current fill.
   *
   * @param x1         start X of the gradient line
   * @param y1         start Y
   * @param x2         end X
   * @param y2         end Y
   * @param positions  array of stop positions in [0.0, 1.0]
   * @param colorsRgba flattened [r,g,b,a] per stop (length = positions.length × 4)
   */
  default void setFillLinearGradient(double x1, double y1, double x2, double y2, double[] positions, double[] colorsRgba) { RenderDiagnostics.unsupported(this, RenderFeature.LINEAR_GRADIENT, "setFillLinearGradient"); }

  /**
   * Set a radial gradient as the current fill.
   *
   * @param cx         centre X
   * @param cy         centre Y
   * @param r          radius
   * @param positions  array of stop positions in [0.0, 1.0]
   * @param colorsRgba flattened [r,g,b,a] per stop
   */
  default void setFillRadialGradient(double cx, double cy, double r, double[] positions, double[] colorsRgba) { RenderDiagnostics.unsupported(this, RenderFeature.RADIAL_GRADIENT, "setFillRadialGradient"); }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: text alignment & blend mode
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Set text alignment for subsequent {@link #drawText} calls.
   *
   * @param hAlign horizontal: "left", "center", or "right"
   * @param vAlign vertical: "baseline", "top", "middle", or "bottom"
   */
  default void setTextAlign(String hAlign, String vAlign) { RenderDiagnostics.unsupported(this, RenderFeature.TEXT_ALIGNMENT, "setTextAlign"); }

  /**
   * Sets how text is placed relative to its drawing point.
   *
   * @throws UnsupportedOperationException if the renderer has no {@link RenderFeature#TEXT_ALIGNMENT}
   */
  default void setTextAlign(TextHorizontalAlign horizontal, TextVerticalAlign vertical) {
    require(RenderFeature.TEXT_ALIGNMENT);
    setTextAlign(horizontal.apiName(), vertical.apiName());
  }

  /**
   * Set the compositing blend mode for subsequent draw calls.
   *
   * @param mode blend mode name, e.g. "normal", "additive", "multiply"
   */
  default void setBlendMode(String mode) { RenderDiagnostics.unsupported(this, RenderFeature.BLEND_MODES, "setBlendMode"); }

  /**
   * Sets how drawing is combined with what is already there.
   *
   * @throws UnsupportedOperationException if the renderer doesn't support the mode
   */
  default void setBlendMode(RenderBlendMode mode) {
    getCapabilities().requireBlendMode(mode);
    setBlendMode(mode.apiName());
  }

  // ──────────────────────────────────────────────────────────────────────────
  //  Optional: offscreen rendering and composition
  // ──────────────────────────────────────────────────────────────────────────

  /**
   * Creates an offscreen surface, which the caller must dispose of.
   *
   * @param width width in logical pixels
   * @param height height in logical pixels
   * @param pixelScale physical pixels per logical pixel
   * @throws UnsupportedOperationException if the renderer has no {@link
   *     RenderFeature#OFFSCREEN_RENDER_TARGETS}
   */
  default RenderTarget2D createRenderTarget(double width, double height, double pixelScale) {
    require(RenderFeature.OFFSCREEN_RENDER_TARGETS);
    throw new IllegalStateException("Renderer advertised offscreen targets without implementing creation");
  }

  /**
   * Draws an offscreen surface created by the same renderer, scaled to the given size.
   *
   * @throws UnsupportedOperationException if the renderer has no {@link
   *     RenderFeature#OFFSCREEN_RENDER_TARGETS}
   */
  default void drawRenderTarget(
      RenderTarget2D target,
      double x,
      double y,
      double width,
      double height
  ) {
    require(RenderFeature.OFFSCREEN_RENDER_TARGETS);
    throw new IllegalStateException("Renderer advertised offscreen targets without implementing drawing");
  }

  /** Multiply the current offscreen target's alpha by another target's alpha. */
  default void applyAlphaMask(RenderTarget2D mask) {
    require(RenderFeature.ALPHA_MASKS);
    throw new IllegalStateException("Renderer advertised alpha masks without implementing them");
  }

  /**
   * Set a full 4x5 colour matrix for subsequent image draws.
   *
   * <p>The matrix is laid out row-major as 20 doubles. Backends that do not
   * support image colour transforms may ignore this request.</p>
   */
  default void setColorMatrix(double[] matrix) { RenderDiagnostics.unsupported(this, RenderFeature.COLOR_MATRIX, "setColorMatrix"); }

  /** Clear any previously configured colour matrix. */
  default void clearColorMatrix() { RenderDiagnostics.unsupported(this, RenderFeature.COLOR_MATRIX, "clearColorMatrix"); }

  /**
   * Set a blur radius for subsequent draw calls.
   *
   * <p>Backends may apply this as a post-effect during image and text draws.</p>
   */
  default void setBlurRadius(double radius) { RenderDiagnostics.unsupported(this, RenderFeature.BLUR, "setBlurRadius"); }
}
