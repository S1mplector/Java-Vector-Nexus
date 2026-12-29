package com.jvn.web;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import org.teavm.jso.JSObject;
import org.teavm.jso.canvas.CanvasImageSource;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSNumber;

import com.jvn.core.math.Capsule2;
import com.jvn.core.math.Scalars;
import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.RenderFeature;
import com.jvn.core.scene2d.RenderBlendMode;
import com.jvn.core.scene2d.RendererCapabilities;
import com.jvn.render.RenderSurface;

/**
 * Draws 2D scenes on the canvas of a web page.
 *
 * <p>Coordinates are logical: the canvas is scaled once at the beginning to the pixels of the screen. Images
 * that the browser is still loading are left out until they have arrived. Text drawn with {@code drawText}
 * always uses Arial. {@link #CAPABILITIES} lists what is supported beyond the basics.
 */
public class WebRenderer implements Blitter2D {
  /** What this renderer can draw, including the blend modes. */
  public static final RendererCapabilities CAPABILITIES = RendererCapabilities.of(
      "Canvas 2D",
      RenderFeature.AFFINE_TRANSFORM,
      RenderFeature.VECTOR_PATHS,
      RenderFeature.ADVANCED_STROKE,
      RenderFeature.RECTANGULAR_CLIP,
      RenderFeature.POLYGONS,
      RenderFeature.TEXT_ALIGNMENT)
      .withBlendModes(
          RenderBlendMode.NORMAL,
          RenderBlendMode.ADDITIVE,
          RenderBlendMode.MULTIPLY,
          RenderBlendMode.SCREEN,
          RenderBlendMode.DESTINATION_IN);

  private final RenderSurface surface;
  private final CanvasRenderingContext2D context;
  private final WebImageCache imageCache;
  private final Deque<RenderState> stateStack = new ArrayDeque<>();
  private RenderState state = new RenderState();

  /**
   * Colors as CSS text and the line width, saved by {@code push} and restored by {@code pop}. The canvas saves
   * the same values itself; this copy is needed to set them again after another color was used.
   */
  private static class RenderState {
    String fillStyle = "#000000";
    String strokeStyle = "#000000";
    double lineWidth = 1.0;

    /** Returns a copy for the stack. */
    RenderState copy() {
      RenderState copy = new RenderState();
      copy.fillStyle = fillStyle;
      copy.strokeStyle = strokeStyle;
      copy.lineWidth = lineWidth;
      return copy;
    }
  }

  /**
   * Creates a renderer.
   *
   * @param surface surface to draw on, which must be a {@link WebCanvasRenderSurface}
   */
  public WebRenderer(RenderSurface surface) {
    if (!(surface instanceof WebCanvasRenderSurface webSurface)) {
      throw new IllegalArgumentException("WebRenderer requires WebCanvasRenderSurface");
    }
    this.surface = surface;
    this.context = webSurface.getContext2D();
    this.context.scale(surface.getPixelScale(), surface.getPixelScale());
    this.imageCache = new WebImageCache();
  }

  @Override
  public RendererCapabilities getCapabilities() { return CAPABILITIES; }

  @Override
  public void clear(double r, double g, double b, double a) {
    context.setFillStyle(rgbToCss(r, g, b, a));
    context.fillRect(0, 0, surface.getWidth(), surface.getHeight());
    context.setFillStyle(state.fillStyle);
  }

  @Override
  public void setFill(double r, double g, double b, double a) {
    state.fillStyle = rgbToCss(r, g, b, a);
    context.setFillStyle(state.fillStyle);
  }

  @Override
  public void setStroke(double r, double g, double b, double a) {
    state.strokeStyle = rgbToCss(r, g, b, a);
    context.setStrokeStyle(state.strokeStyle);
  }

  @Override
  public void setStrokeWidth(double w) {
    state.lineWidth = w;
    context.setLineWidth(w);
  }

  @Override
  public void setGlobalAlpha(double a) {
    context.setGlobalAlpha(Scalars.clampFinite(a, 0.0, 1.0));
  }

  @Override
  public void setFont(String family, double size, boolean bold) {
    String font = (bold ? "bold " : "") + size + "px " + (family != null ? family : "Arial");
    context.setFont(font);
  }

  @Override
  public void push() {
    context.save();
    stateStack.push(state.copy());
  }

  @Override
  public void pop() {
    if (stateStack.isEmpty()) return;
    context.restore();
    state = stateStack.pop();
  }

  @Override
  public void translate(double x, double y) {
    context.translate(x, y);
  }

  @Override
  public void rotateDeg(double degrees) {
    context.rotate(Math.toRadians(degrees));
  }

  @Override
  public void scale(double sx, double sy) {
    context.scale(sx, sy);
  }

  @Override
  public void transform(double mxx, double myx, double mxy, double myy, double tx, double ty) {
    context.transform(mxx, myx, mxy, myy, tx, ty);
  }

  @Override
  public void fillRect(double x, double y, double w, double h) {
    context.fillRect(x, y, w, h);
  }

  @Override
  public void strokeRect(double x, double y, double w, double h) {
    context.strokeRect(x, y, w, h);
  }

  @Override
  public void fillCircle(double cx, double cy, double radius) {
    context.beginPath();
    context.arc(cx, cy, radius, 0, Math.PI * 2);
    context.fill();
  }

  @Override
  public void strokeCircle(double cx, double cy, double radius) {
    context.beginPath();
    context.arc(cx, cy, radius, 0, Math.PI * 2);
    context.stroke();
  }

  @Override
  public void drawLine(double x1, double y1, double x2, double y2) {
    context.beginPath();
    context.moveTo(x1, y1);
    context.lineTo(x2, y2);
    context.stroke();
  }

  @Override
  public void drawImage(String classpath, double x, double y, double w, double h) {
    if (classpath == null) return;
    CanvasImageSource img = imageCache.getOrLoad(classpath);
    if (img != null) {
      context.drawImage(img, x, y, w, h);
    }
  }

  @Override
  public void drawImageRegion(String classpath, double sx, double sy, double sw, double sh,
                              double dx, double dy, double dw, double dh) {
    if (classpath == null) return;
    CanvasImageSource img = imageCache.getOrLoad(classpath);
    if (img != null) {
      context.drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh);
    }
  }

  @Override
  public void drawText(String text, double x, double y, double size, boolean bold) {
    if (text == null) return;
    setFont("Arial", size, bold);
    context.fillText(text, x, y);
  }

  @Override
  public double measureTextWidth(String text, double size, boolean bold) {
    if (text == null) return 0;
    setFont("Arial", size, bold);
    return context.measureText(text).getWidth();
  }

  @Override
  public void setClipRect(double x, double y, double w, double h) {
    context.beginPath();
    context.rect(x, y, w, h);
    context.clip();
  }

  @Override
  public void setTextAlign(String hAlign, String vAlign) {
    if (hAlign != null) {
      context.setTextAlign(normalizeHorizontalTextAlign(hAlign));
    }
    if (vAlign != null) {
      context.setTextBaseline(normalizeVerticalTextAlign(vAlign));
    }
  }

  @Override
  public void setBlendMode(String mode) {
    if (mode != null) {
      String normalized = switch (mode.toLowerCase(Locale.ROOT)) {
        case "normal" -> "source-over";
        case "add", "additive" -> "lighter";
        default -> mode.toLowerCase(Locale.ROOT);
      };
      context.setGlobalCompositeOperation(normalized);
    }
  }

  @Override
  public void beginPath() {
    context.beginPath();
  }

  @Override
  public void moveTo(double x, double y) {
    context.moveTo(x, y);
  }

  @Override
  public void lineTo(double x, double y) {
    context.lineTo(x, y);
  }

  @Override
  public void closePath() {
    context.closePath();
  }

  @Override
  public void fillPath() {
    context.fill();
  }

  @Override
  public void strokePath() {
    context.stroke();
  }

  @Override
  public void setStrokeCap(String cap) {
    context.setLineCap(cap == null ? "square" : cap.toLowerCase(Locale.ROOT));
  }

  @Override
  public void setStrokeJoin(String join) {
    context.setLineJoin(join == null ? "miter" : join.toLowerCase(Locale.ROOT));
  }

  @Override
  public void setDash(double[] dashes, double phase) {
    double[] source = dashes == null ? new double[0] : dashes;
    JSArray<JSObject> values = new JSArray<>(source.length);
    for (int index = 0; index < source.length; index++) {
      values.set(index, JSNumber.valueOf(Math.max(0.0, source[index])));
    }
    context.setLineDash(values);
    context.setLineDashOffset(phase);
  }

  @Override
  public void fillPolygon(double[] xy) {
    if (drawPolygonPath(xy)) context.fill();
  }

  @Override
  public void strokePolygon(double[] xy) {
    if (drawPolygonPath(xy)) context.stroke();
  }

  @Override
  public void fillCapsule(Capsule2 capsule) {
    if (capsule == null) return;
    context.save();
    context.setStrokeStyle(state.fillStyle);
    context.setLineWidth(capsule.r * 2.0);
    context.setLineCap("round");
    drawLine(capsule.x1, capsule.y1, capsule.x2, capsule.y2);
    context.restore();
  }

  /**
   * Makes a closed shape the current path of the canvas.
   *
   * @param xy points as x and y in turn
   * @return {@code false} if there are fewer than three points or a coordinate is missing; the path is then
   *     unchanged
   */
  private boolean drawPolygonPath(double[] xy) {
    if (xy == null || xy.length < 6 || xy.length % 2 != 0) return false;
    context.beginPath();
    context.moveTo(xy[0], xy[1]);
    for (int i = 2; i < xy.length; i += 2) {
      context.lineTo(xy[i], xy[i + 1]);
    }
    context.closePath();
    return true;
  }

  /** Writes a color for CSS. The parts go from 0 to 1 and are limited to that range. */
  static String rgbToCss(double r, double g, double b, double a) {
    int red = colorChannel(r);
    int green = colorChannel(g);
    int blue = colorChannel(b);
    double alpha = Scalars.clampFinite(a, 0.0, 1.0);
    if (alpha < 1.0) return "rgba(" + red + "," + green + "," + blue + "," + alpha + ")";
    return "rgb(" + red + "," + green + "," + blue + ")";
  }

  /** Turns a part of a color from 0 to 1 into 0 to 255. */
  private static int colorChannel(double value) {
    return (int) Math.round(Scalars.clampFinite(value, 0.0, 1.0) * 255.0);
  }

  /** Returns the horizontal alignment in the words of the canvas. Unknown ones become {@code left}. */
  private static String normalizeHorizontalTextAlign(String align) {
    return switch (align.toLowerCase(Locale.ROOT)) {
      case "left", "center", "right", "start", "end" -> align.toLowerCase(Locale.ROOT);
      default -> "left";
    };
  }

  /**
   * Returns the vertical alignment in the words of the canvas, where {@code center} is called {@code middle}.
   * Unknown ones become {@code alphabetic}, which places the text on its baseline.
   */
  private static String normalizeVerticalTextAlign(String align) {
    return switch (align.toLowerCase(Locale.ROOT)) {
      case "top", "hanging", "middle", "alphabetic", "ideographic", "bottom" ->
          align.toLowerCase(Locale.ROOT);
      case "center" -> "middle";
      default -> "alphabetic";
    };
  }
}
