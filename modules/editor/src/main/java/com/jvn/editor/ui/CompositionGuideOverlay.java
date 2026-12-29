package com.jvn.editor.ui;

import java.util.EnumMap;
import java.util.Map;
import java.util.prefs.Preferences;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

/**
 * Lines over a preview that help with composing a picture, such as the rule of thirds and the golden ratio. The
 * story and scene previews, the full screen preview and Puppeteer each have an overlay of their own.
 *
 * <p>Which guides are shown is one choice for the whole editor. It is saved in the user's Java preferences, and
 * a change in the menu updates every open overlay at once. The overlay doesn't react to the mouse and is
 * redrawn when its size or a guide changes. It must be used on the JavaFX thread.
 */
public final class CompositionGuideOverlay extends Pane {
  /** The golden ratio, about 1.618. */
  public static final double PHI = (1.0 + Math.sqrt(5.0)) / 2.0;

  /**
   * The guides, with their names in the menu. The names of the constants are part of the saved preferences and
   * must not be changed.
   */
  public enum Guide {
    THIRDS("Rule of Thirds", false),
    GOLDEN_RATIO("Golden Ratio Grid + Spiral", false),
    GOLDEN_SPIRAL("Golden Spiral", false),
    DIAGONALS("Diagonal Method", false),
    CENTER("Center Crosshair", false),
    SAFE_AREAS("Action / Title Safe Areas", false);

    private final String label;
    private final boolean defaultEnabled;

    /**
     * Creates a guide.
     *
     * @param label name in the menu
     * @param defaultEnabled whether it is shown until the user chooses otherwise
     */
    Guide(String label, boolean defaultEnabled) {
      this.label = label;
      this.defaultEnabled = defaultEnabled;
    }
  }

  private static final Preferences PREFS = Preferences.userNodeForPackage(CompositionGuideOverlay.class);
  /** Whether each guide is shown, shared by all overlays. Changes are saved at once. */
  private static final Map<Guide, BooleanProperty> ENABLED = new EnumMap<>(Guide.class);
  private final Canvas canvas = new Canvas();
  private final Map<Guide, BooleanProperty> guides;
  // The guides outlive every overlay and refer to this listener only weakly, so that a closed preview can be
  // collected. This field keeps the listener alive for as long as the overlay.
  private final ChangeListener<Boolean> redraw = (obs, oldValue, value) -> draw();
  /** Width of the game in its own pixels, or 0 to use the whole overlay. */
  private double virtualWidth;
  private double virtualHeight;

  static {
    for (Guide guide : Guide.values()) {
      ENABLED.put(guide, new SimpleBooleanProperty(
          PREFS.getBoolean("compositionGuide." + guide.name(), guide.defaultEnabled)));
      ENABLED.get(guide).addListener((obs, oldValue, enabled) ->
          PREFS.putBoolean("compositionGuide." + guide.name(), enabled));
    }
  }

  /** Creates an overlay that shows the guides chosen in the menu made by {@link #createMenu()}. */
  public CompositionGuideOverlay() {
    this(ENABLED);
  }

  /** Creates an overlay for other guide switches, so that tests don't change the user's saved ones. */
  CompositionGuideOverlay(Map<Guide, BooleanProperty> guides) {
    this.guides = guides;
    setMouseTransparent(true);
    setPickOnBounds(false);
    setMinSize(0.0, 0.0);
    setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    getChildren().add(canvas);
    for (BooleanProperty property : guides.values()) {
      property.addListener(new WeakChangeListener<>(redraw));
    }
  }

  @Override
  protected void layoutChildren() {
    double width = Math.max(0.0, getWidth());
    double height = Math.max(0.0, getHeight());
    canvas.setWidth(width);
    canvas.setHeight(height);
    draw();
  }

  /**
   * Creates a menu with a check box for each guide. Several menus may exist at the same time and stay in sync,
   * because they are bound to the same settings.
   */
  public static Menu createMenu() {
    Menu menu = new Menu("Composition Guides");
    for (Guide guide : Guide.values()) {
      CheckMenuItem item = new CheckMenuItem(guide.label);
      item.selectedProperty().bindBidirectional(ENABLED.get(guide));
      menu.getItems().add(item);
    }
    return menu;
  }

  /**
   * Sets the size of the game, so that the guides cover its picture and not the empty bars beside it. Only the
   * proportions matter.
   *
   * @param width width in pixels; 0, negative or not finite to use the whole overlay
   * @param height height in pixels; 0, negative or not finite to use the whole overlay
   */
  public void setVirtualResolution(double width, double height) {
    virtualWidth = Double.isFinite(width) && width > 0.0 ? width : 0.0;
    virtualHeight = Double.isFinite(height) && height > 0.0 ? height : 0.0;
    draw();
  }

  /** Returns the positions of the two lines of the golden ratio grid, as fractions of the width or height. */
  static double[] goldenGridFractions() {
    double edge = 1.0 / (PHI * PHI);
    return new double[] {edge, 1.0 - edge};
  }

  /**
   * Returns the point around which the spiral turns: where the right and the upper line of the golden ratio
   * grid cross.
   *
   * @return x and y in pixels
   */
  static double[] goldenSpiralPole(double width, double height) {
    double[] fractions = goldenGridFractions();
    return new double[] {width * fractions[1], height * fractions[0]};
  }

  /**
   * Returns points on the golden spiral, from its center to its outer end. The spiral grows by the golden ratio
   * with each quarter turn and makes 2.75 turns.
   *
   * <p>It is as large as the frame allows, less a small margin. The size is found by checking every point and
   * not only the outer end, because in a wide frame an earlier turn may touch another edge first.
   *
   * @param width width of the frame in pixels
   * @param height height of the frame in pixels
   * @return at least 241 points as x and y
   */
  static double[][] goldenSpiralPoints(double width, double height) {
    double[] pole = goldenSpiralPole(width, height);
    double centerX = pole[0];
    double centerY = pole[1];
    double turns = 2.75;
    double thetaMax = turns * Math.PI * 2.0;
    double growth = Math.log(PHI) / (Math.PI / 2.0);
    double targetDx = -centerX;
    double targetDy = height - centerY;
    double endAngle = Math.atan2(-targetDy, targetDx);
    int segments = Math.max(240, (int) Math.ceil(thetaMax * 24.0));

    // Find the largest exact golden spiral whose complete sampled path fits in
    // the virtual frame. This avoids sizing only from the final radius, which
    // can push an earlier outer turn through another edge of a wide frame.
    double maximumRadius = Double.POSITIVE_INFINITY;
    for (int i = 0; i <= segments; i++) {
      double progress = thetaMax * i / segments;
      double theta = endAngle - thetaMax + progress;
      double radiusFactor = Math.exp(growth * (progress - thetaMax));
      double dx = radiusFactor * Math.cos(theta);
      double dy = -radiusFactor * Math.sin(theta);
      if (dx > 1e-12) maximumRadius = Math.min(maximumRadius, (width - centerX) / dx);
      else if (dx < -1e-12) maximumRadius = Math.min(maximumRadius, centerX / -dx);
      if (dy > 1e-12) maximumRadius = Math.min(maximumRadius, (height - centerY) / dy);
      else if (dy < -1e-12) maximumRadius = Math.min(maximumRadius, centerY / -dy);
    }
    maximumRadius *= 0.985;

    double[][] points = new double[segments + 1][2];
    for (int i = 0; i <= segments; i++) {
      double progress = thetaMax * i / segments;
      double theta = endAngle - thetaMax + progress;
      double radius = maximumRadius * Math.exp(growth * (progress - thetaMax));
      points[i][0] = centerX + radius * Math.cos(theta);
      points[i][1] = centerY - radius * Math.sin(theta);
    }
    return points;
  }

  /**
   * Returns where the game's picture is within an area if it is fitted into it and centered.
   *
   * @return x, y, width and height. If one of the sizes is unknown, this is the whole area.
   */
  static double[] fittedFrame(double hostWidth, double hostHeight, double virtualWidth, double virtualHeight) {
    if (hostWidth <= 0.0 || hostHeight <= 0.0 || virtualWidth <= 0.0 || virtualHeight <= 0.0) {
      return new double[] {0.0, 0.0, Math.max(0.0, hostWidth), Math.max(0.0, hostHeight)};
    }
    double scale = Math.min(hostWidth / virtualWidth, hostHeight / virtualHeight);
    double width = virtualWidth * scale;
    double height = virtualHeight * scale;
    return new double[] {(hostWidth - width) / 2.0, (hostHeight - height) / 2.0, width, height};
  }

  /** Returns the width of the canvas in pixels, for tests. */
  double renderedWidth() {
    return canvas.getWidth();
  }

  /** Returns the height of the canvas in pixels, for tests. */
  double renderedHeight() {
    return canvas.getHeight();
  }

  /** Returns the area that the guides cover, as x, y, width and height. */
  double[] renderedFrame() {
    return fittedFrame(getWidth(), getHeight(), virtualWidth, virtualHeight);
  }

  /**
   * Draws all enabled guides into the area of the game's picture. The golden ratio guide includes the spiral,
   * which can also be shown alone.
   */
  private void draw() {
    double width = getWidth();
    double height = getHeight();
    GraphicsContext gc = canvas.getGraphicsContext2D();
    gc.clearRect(0, 0, width, height);
    if (width <= 1.0 || height <= 1.0) return;

    double[] frame = fittedFrame(width, height, virtualWidth, virtualHeight);
    double frameWidth = frame[2];
    double frameHeight = frame[3];

    gc.save();
    gc.beginPath();
    gc.rect(frame[0], frame[1], frameWidth, frameHeight);
    gc.clip();
    gc.translate(frame[0], frame[1]);
    gc.setLineWidth(1.0);
    if (enabled(Guide.THIRDS)) drawGrid(gc, frameWidth, frameHeight, new double[] {1.0 / 3.0, 2.0 / 3.0}, Color.web("#ffffff", 0.72));
    boolean goldenRatioEnabled = enabled(Guide.GOLDEN_RATIO);
    if (goldenRatioEnabled) drawGrid(gc, frameWidth, frameHeight, goldenGridFractions(), Color.web("#ffd45c", 0.82));
    if (enabled(Guide.DIAGONALS)) drawDiagonals(gc, frameWidth, frameHeight);
    if (enabled(Guide.CENTER)) drawCenter(gc, frameWidth, frameHeight);
    if (enabled(Guide.SAFE_AREAS)) drawSafeAreas(gc, frameWidth, frameHeight);
    if (goldenRatioEnabled || enabled(Guide.GOLDEN_SPIRAL)) drawGoldenSpiral(gc, frameWidth, frameHeight);
    gc.restore();
  }

  /** Returns whether a guide is shown. */
  private boolean enabled(Guide guide) {
    return guides.get(guide).get();
  }

  /**
   * Draws a vertical and a horizontal line at each of the positions.
   *
   * @param fractions positions as fractions of the width and height
   */
  private static void drawGrid(GraphicsContext gc, double width, double height, double[] fractions, Color color) {
    gc.setStroke(color);
    for (double fraction : fractions) {
      strokeLine(gc, width * fraction, 0.0, width * fraction, height);
      strokeLine(gc, 0.0, height * fraction, width, height * fraction);
    }
  }

  /**
   * Draws lines at 45 degrees from each corner, as long as the shorter side. In a picture that isn't square,
   * they are not its diagonals.
   */
  private static void drawDiagonals(GraphicsContext gc, double width, double height) {
    gc.setStroke(Color.web("#71d7ff", 0.70));
    double length = Math.min(width, height);
    strokeLine(gc, 0, 0, length, length);
    strokeLine(gc, width, 0, width - length, length);
    strokeLine(gc, 0, height, length, height - length);
    strokeLine(gc, width, height, width - length, height - length);
  }

  /** Draws a small cross in the middle. */
  private static void drawCenter(GraphicsContext gc, double width, double height) {
    gc.setStroke(Color.web("#ff6f91", 0.84));
    double radius = Math.max(8.0, Math.min(width, height) * 0.025);
    strokeLine(gc, width / 2.0 - radius, height / 2.0, width / 2.0 + radius, height / 2.0);
    strokeLine(gc, width / 2.0, height / 2.0 - radius, width / 2.0, height / 2.0 + radius);
  }

  /**
   * Draws the area in which action should stay, 5 percent from the edges, and that for text, 10 percent from
   * the edges.
   */
  private static void drawSafeAreas(GraphicsContext gc, double width, double height) {
    gc.setStroke(Color.web("#7dff9d", 0.68));
    strokeInsetRect(gc, width, height, 0.05); // modern action-safe boundary
    gc.setStroke(Color.web("#ffcf70", 0.72));
    strokeInsetRect(gc, width, height, 0.10); // modern title-safe boundary
  }

  /**
   * Draws a rectangle inside the frame.
   *
   * @param inset distance from each edge as a fraction of the width or height
   */
  private static void strokeInsetRect(GraphicsContext gc, double width, double height, double inset) {
    double x = width * inset;
    double y = height * inset;
    gc.strokeRect(snap(x), snap(y), Math.max(0.0, width - 2.0 * x), Math.max(0.0, height - 2.0 * y));
  }

  /** Draws the exact logarithmic golden spiral, growing by phi every quarter turn. */
  private static void drawGoldenSpiral(GraphicsContext gc, double width, double height) {
    gc.setStroke(Color.web("#ffd45c", 0.92));
    gc.setLineWidth(1.35);
    double[][] points = goldenSpiralPoints(width, height);
    gc.beginPath();
    for (int i = 0; i < points.length; i++) {
      if (i == 0) gc.moveTo(points[i][0], points[i][1]);
      else gc.lineTo(points[i][0], points[i][1]);
    }
    gc.stroke();
  }

  /** Draws a line on whole pixels, so that it is sharp. */
  private static void strokeLine(GraphicsContext gc, double x1, double y1, double x2, double y2) {
    gc.strokeLine(snap(x1), snap(y1), snap(x2), snap(y2));
  }

  /**
   * Moves a coordinate to the middle of its pixel. A line of one pixel width would otherwise be blurred over
   * two.
   */
  private static double snap(double value) {
    return Math.floor(value) + 0.5;
  }
}
