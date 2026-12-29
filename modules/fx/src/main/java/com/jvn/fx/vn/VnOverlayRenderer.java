package com.jvn.fx.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.math.Scalars;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.ui.VnFacetSpec;
import com.jvn.core.vn.ui.VnOverlayButtonSpec;
import com.jvn.core.vn.ui.VnOverlayScreenSpec;
import com.jvn.core.vn.ui.VnReactiveOverlayScreenSpec;
import com.jvn.core.vn.ui.VnReactiveScreenLoader;
import com.jvn.fx.ui.FxTextMetrics;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * Draws story overlay screens and their facets, and finds the overlay button under the mouse.
 *
 * <p>An overlay screen is a panel with a title, a text and buttons above the scene. Several can be open at
 * once; the last one is on top. A facet adds texts, pictures, bars and source code to a screen, whose contents
 * follow the variables of the story. A facet can also decorate dialogue without being a screen of its own.
 */
final class VnOverlayRenderer {
  /**
   * Font families from the current UI style.
   *
   * @param name font of titles
   * @param dialogue font of texts
   * @param choice font of buttons
   */
  record FontFamilies(String name, String dialogue, String choice) {}

  private final GraphicsContext gc;
  private final FxTextMetrics textMetrics;
  private final Function<String, Image> loadImage;
  private final UnaryOperator<String> resolveText;
  /** Prepared source code, kept for as long as its element exists. */
  private final Map<VnFacetSpec.Node, FacetCodeBlock> facetCode = new WeakHashMap<>();
  private AssetCatalog assets = new AssetCatalog();
  private VnState dialogueFacetState;
  private String dialogueFacetId;
  private VnReactiveOverlayScreenSpec dialogueFacet;

  /**
   * Creates a renderer.
   *
   * @param gc context to draw on
   * @param textMetrics measures the texts
   * @param loadImage loads a picture by its path; may return {@code null}
   * @param resolveText translates a text and fills in its variables
   */
  VnOverlayRenderer(GraphicsContext gc, FxTextMetrics textMetrics,
                    Function<String, Image> loadImage, UnaryOperator<String> resolveText) {
    this.gc = gc;
    this.textMetrics = textMetrics;
    this.loadImage = loadImage;
    this.resolveText = resolveText;
  }

  /**
   * Sets the project from which facets and source code are loaded, and drops what was loaded from the previous
   * one.
   */
  void setAssets(AssetCatalog assets) {
    this.assets = assets;
    facetCode.clear();
    dialogueFacetState = null;
    dialogueFacet = null;
  }

  /**
   * Finds the button at a point. Screens are searched from the top down, and a modal screen blocks those below
   * it.
   *
   * @param state current state; may be {@code null}
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @return the button, or {@code null} if there is none
   */
  VnOverlayButtonSpec hoveredButton(VnState state, double width, double height, double mouseX, double mouseY) {
    if (state == null || !state.hasOverlayScreens()) return null;
    List<VnOverlayScreenSpec> screens = state.getOverlayScreens();
    for (int screenIndex = screens.size() - 1; screenIndex >= 0; screenIndex--) {
      VnOverlayScreenSpec screen = screens.get(screenIndex);
      if (screen == null) continue;
      if (screen instanceof VnReactiveOverlayScreenSpec reactive && !reactive.isVisibleNow()) continue;
      ScreenGeometry screenGeometry = computeOverlayScreenGeometry(screen, width, height);
      List<VnOverlayButtonSpec> buttons = screen.getButtons();
      for (int i = buttons.size() - 1; i >= 0; i--) {
        VnOverlayButtonSpec button = buttons.get(i);
        if (button == null || !button.enabled()) continue;
        VnButtonGeometry geometry = computeOverlayButtonGeometry(button, screenGeometry, width, height);
        if (geometry.contains(mouseX, mouseY)) return button;
      }
      if (screen.isModal()) break;
    }
    return null;
  }

  /**
   * Draws all visible overlay screens from the bottom up. The scene behind them is darkened once if any of them
   * asks for it.
   *
   * @param state current state; may be {@code null}
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param hoveredButton button to highlight, or {@code null}
   * @param fonts fonts of the current style
   */
  void renderScreens(VnState state, double width, double height, VnOverlayButtonSpec hoveredButton, FontFamilies fonts) {
    if (state == null || !state.hasOverlayScreens()) return;
    boolean dimDrawn = false;
    for (VnOverlayScreenSpec screen : state.getOverlayScreens()) {
      if (screen == null) continue;
      if (screen instanceof VnReactiveOverlayScreenSpec reactive && !reactive.isVisibleNow()) continue;
      if (screen.isDimBackground() && !dimDrawn) {
        gc.setFill(Color.rgb(0, 0, 0, 0.42));
        gc.fillRect(0, 0, width, height);
        dimDrawn = true;
      }
      ScreenGeometry screenGeometry = computeOverlayScreenGeometry(screen, width, height);
      renderOverlayPanel(screen, screenGeometry, fonts);
      if (screen instanceof VnReactiveOverlayScreenSpec reactive && reactive.getFacet() != null) {
        renderFacet(reactive, screenGeometry, fonts);
      }
      for (VnOverlayButtonSpec button : screen.getButtons()) {
        if (button == null || !button.enabled()) continue;
        VnButtonGeometry geometry = computeOverlayButtonGeometry(button, screenGeometry, width, height);
        renderOverlayButton(button, geometry, sameOverlayButton(hoveredButton, button), fonts);
      }
    }
  }

  // Dialogue facets are passive decorations. Their ID and bindings follow saved/rolled-back story variables.
  /**
   * Draws the decoration that the variable {@code ui.dialogueFacet} names while a line is shown. The definition
   * is only loaded when the name or the state changes. Names with other characters than letters, digits,
   * {@code _} and {@code -} are ignored.
   *
   * @param showingDialogue whether a line is shown; without one, there is no decoration
   * @param fonts fonts of the current style
   */
  void renderDialogueFacet(VnState state, double width, double height, boolean showingDialogue, FontFamilies fonts) {
    Object setting = showingDialogue ? state.getVariable("ui.dialogueFacet") : null;
    String id = setting instanceof String name && !name.isBlank() ? name : null;
    if (state != dialogueFacetState || !Objects.equals(id, dialogueFacetId)) {
      facetCode.clear();
      dialogueFacetState = state;
      dialogueFacetId = id;
      dialogueFacet = null;
      if (id != null && id.matches("[A-Za-z0-9_-]+")) {
        var definition = VnReactiveScreenLoader.load(assets, id).screen();
        if (definition != null) dialogueFacet = new VnReactiveOverlayScreenSpec(definition, state, false);
      }
    }
    if (dialogueFacet != null && dialogueFacet.isVisibleNow()) {
      renderFacet(dialogueFacet, computeOverlayScreenGeometry(dialogueFacet, width, height), fonts);
    }
  }

  /**
   * Draws the elements of a facet in the order of its definition. The position and size of an element are
   * fractions of its parent. If the parent is hidden or defined later, they refer to the whole screen.
   *
   * @param root place of the screen
   */
  private void renderFacet(VnReactiveOverlayScreenSpec screen, ScreenGeometry root, FontFamilies fonts) {
    VnFacetSpec facet = screen.getFacet();
    if (facet == null) return;
    Map<String, ScreenGeometry> geometryById = new HashMap<>();
    geometryById.put(facet.rootId(), root);
    geometryById.put("root", root);
    for (VnFacetSpec.Node node : facet.nodes()) {
      if (node == null || !screen.isFacetNodeVisible(node)) continue;
      ScreenGeometry parent = geometryById.getOrDefault(node.parent(), root);
      ScreenGeometry box = new ScreenGeometry(
          parent.x() + parent.width() * node.x(),
          parent.y() + parent.height() * node.y(),
          Math.max(1, parent.width() * node.width()),
          Math.max(1, parent.height() * node.height())
      );
      geometryById.put(node.id(), box);
      switch (node.type()) {
        case GROUP -> { }
        case CODE -> facetCode.computeIfAbsent(node, ignored -> new FacetCodeBlock()).draw(
            gc, assets, screen.resolveFacetText(node.source()), screen.resolveFacetText(node.region()),
            box.x(), box.y(), box.width(), box.height());
        case TEXT -> {
          String value = screen.resolveFacetText(node.text());
          if (!value.isBlank()) {
            gc.setFill(Color.rgb(236, 240, 248, 0.98));
            gc.setFont(Font.font(fonts.dialogue(), FontWeight.NORMAL, Math.max(12, box.height() * 0.42)));
            double lineY = box.y() + Math.min(box.height() * 0.7, 22);
            for (String line : wrapText(value, box.width(), gc.getFont())) {
              gc.fillText(line, box.x(), lineY);
              lineY += Math.max(16, gc.getFont().getSize() * 1.25);
              if (lineY > box.y() + box.height()) break;
            }
          }
        }
        case IMAGE -> {
          String path = screen.resolveFacetText(node.value());
          Image image = path.isBlank() ? null : loadImage.apply(path);
          if (image != null) gc.drawImage(image, box.x(), box.y(), box.width(), box.height());
        }
        case BAR -> {
          double value = Math.max(0.0, Math.min(1.0, screen.resolveFacetNumber(node.value(), 0.0)));
          gc.setFill(Color.rgb(255, 255, 255, 0.12));
          gc.fillRoundRect(box.x(), box.y(), box.width(), box.height(), box.height(), box.height());
          gc.setFill(Color.rgb(82, 210, 255, 0.88));
          gc.fillRoundRect(box.x(), box.y(), box.width() * value, box.height(), box.height(), box.height());
        }
      }
    }
  }

  /**
   * Draws the panel of a screen with title, text and, for a screen that closes by itself, a bar for the
   * remaining time. The bar is full at five seconds or more.
   */
  private void renderOverlayPanel(VnOverlayScreenSpec screen, ScreenGeometry geometry, FontFamilies fonts) {
    if (screen == null || geometry == null) return;
    gc.setFill(Color.rgb(18, 21, 28, 0.95));
    gc.fillRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 22, 22);
    gc.setStroke(Color.rgb(210, 220, 240, 0.22));
    gc.setLineWidth(1.5);
    gc.strokeRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 22, 22);

    double innerX = geometry.x() + 22;
    double innerY = geometry.y() + 20;
    double innerWidth = Math.max(40, geometry.width() - 44);
    gc.setFill(Color.WHITE);
    gc.setFont(Font.font(fonts.name(), FontWeight.BOLD, 22));
    gc.fillText(resolveText.apply(screen.getTitle()), innerX, innerY + 4);

    String screenText = resolveText.apply(screen.getText());
    if (screenText != null && !screenText.isBlank()) {
      gc.setFill(Color.rgb(228, 232, 240, 0.95));
      gc.setFont(Font.font(fonts.dialogue(), FontWeight.NORMAL, 17));
      double textY = innerY + 34;
      for (String line : wrapText(screenText, innerWidth, gc.getFont())) {
        gc.fillText(line, innerX, textY);
        textY += 22;
        if (textY > geometry.y() + geometry.height() - 44) break;
      }
    }

    if (screen.getTimerRemainingMs() > 0) {
      double ratio = Math.max(0.0, Math.min(1.0, screen.getTimerRemainingMs() / 5000.0));
      gc.setFill(Color.rgb(82, 210, 255, 0.65));
      gc.fillRoundRect(
          geometry.x() + 18,
          geometry.y() + geometry.height() - 12,
          Math.max(18, (geometry.width() - 36) * ratio),
          4,
          4,
          4
      );
    }
  }

  /** Draws a button with its label. */
  private void renderOverlayButton(VnOverlayButtonSpec button, VnButtonGeometry geometry, boolean hovered, FontFamilies fonts) {
    if (button == null || geometry == null) return;
    Color fill = hovered ? Color.rgb(74, 122, 214, 0.92) : Color.rgb(43, 49, 60, 0.92);
    Color stroke = hovered ? Color.rgb(144, 192, 255, 0.95) : Color.rgb(255, 255, 255, 0.18);
    gc.setFill(fill);
    gc.fillRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 16, 16);
    gc.setStroke(stroke);
    gc.setLineWidth(1.2);
    gc.strokeRoundRect(geometry.x(), geometry.y(), geometry.width(), geometry.height(), 16, 16);
    String label = resolveText.apply(button.label());
    if (label != null && !label.isBlank()) {
      gc.setFill(Color.WHITE);
      gc.setFont(Font.font(fonts.choice(), FontWeight.NORMAL, 16));
      gc.fillText(label, geometry.x() + 12, geometry.y() + geometry.height() * 0.62);
    }
  }

  /**
   * Returns whether two buttons are the same one. Reactive screens create new button objects, so these are
   * compared by screen and id.
   */
  private static boolean sameOverlayButton(VnOverlayButtonSpec a, VnOverlayButtonSpec b) {
    if (a == null || b == null) return false;
    return Objects.equals(a.screenId(), b.screenId())
        && Objects.equals(a.id(), b.id());
  }

  /**
   * Breaks a text at spaces so that lines fit. A word that is longer than a line stays whole. Existing line
   * breaks count as spaces.
   */
  private List<String> wrapText(String text, double maxWidth, Font font) {
    List<String> lines = new ArrayList<>();
    if (text == null || text.isBlank()) return lines;
    String[] words = text.split("\\s+");
    StringBuilder current = new StringBuilder();
    gc.setFont(font);
    for (String word : words) {
      String candidate = current.length() == 0 ? word : (current + " " + word);
      if (measureText(candidate) <= maxWidth || current.length() == 0) {
        current.setLength(0);
        current.append(candidate);
      } else {
        lines.add(current.toString());
        current.setLength(0);
        current.append(word);
      }
    }
    if (current.length() > 0) lines.add(current.toString());
    return lines;
  }

  /** Returns the width of a text in the canvas's current font. */
  private double measureText(String text) {
    return textMetrics.width(text, gc.getFont());
  }

  /**
   * Works out the place of a screen from its fractions of the scene, at least 40 pixels wide and high if there
   * is room.
   */
  private static ScreenGeometry computeOverlayScreenGeometry(VnOverlayScreenSpec screen, double viewportWidth, double viewportHeight) {
    double x = Scalars.clampFinite(viewportWidth * screen.getX(), 0, viewportWidth);
    double y = Scalars.clampFinite(viewportHeight * screen.getY(), 0, viewportHeight);
    double width = Scalars.clampFinite(viewportWidth * screen.getWidth(), 40, viewportWidth - x);
    double height = Scalars.clampFinite(viewportHeight * screen.getHeight(), 40, viewportHeight - y);
    return new ScreenGeometry(x, y, width, height);
  }

  /**
   * Works out the place of a button. Its position and size are fractions either of its screen or of the whole
   * scene.
   */
  private static VnButtonGeometry computeOverlayButtonGeometry(
      VnOverlayButtonSpec button,
      ScreenGeometry screen,
      double viewportWidth,
      double viewportHeight
  ) {
    double baseX = button.viewportSpace() ? 0.0 : screen.x();
    double baseY = button.viewportSpace() ? 0.0 : screen.y();
    double baseW = button.viewportSpace() ? viewportWidth : screen.width();
    double baseH = button.viewportSpace() ? viewportHeight : screen.height();
    double x = baseX + baseW * button.x();
    double y = baseY + baseH * button.y();
    double width = Math.max(8, baseW * button.width());
    double height = Math.max(8, baseH * button.height());
    return new VnButtonGeometry(x, y, width, height);
  }

  /** Place of a screen or element in scene pixels. */
  private record ScreenGeometry(double x, double y, double width, double height) {}
}
