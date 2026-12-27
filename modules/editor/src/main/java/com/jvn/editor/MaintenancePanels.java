package com.jvn.editor;

import com.jvn.editor.ui.EditorSidebarPanel;
import com.jvn.editor.ui.MaintenanceOverlay;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/** Panels that are switched off while they are being reworked, and how the editor marks them. */
final class MaintenancePanels {
  static final String MAINTENANCE_LATE_MAY_2026 = "Late May 2026";
  private static final boolean ALLOW_MAINTENANCE_TOOL_LAUNCHES =
      Boolean.getBoolean("jvn.editor.allowMaintenanceTools");
  private static final int MAINTENANCE_CHOOSER_STRIPE_WIDTH = 18;
  private static final double MAINTENANCE_CHOOSER_STRIPE_SPEED = 48.0;
  private static final Color MAINTENANCE_CHOOSER_STRIPE_COLOR = Color.rgb(255, 130, 0, 0.28);
  private static final Color MAINTENANCE_CHOOSER_TINT_COLOR = Color.rgb(26, 14, 0, 0.38);

  private MaintenancePanels() {}

  /** Covers a panel with the maintenance notice. A null panel becomes an empty one. */
  static MaintenanceOverlay wrapMaintenance(Node content) {
    return MaintenanceOverlay.wrap(content == null ? new StackPane() : content, MAINTENANCE_LATE_MAY_2026);
  }

  /** Returns true if the panel is being reworked, whether or not it can still be opened. */
  static boolean isUnderMaintenancePanel(EditorSidebarPanel panel) {
    return panel == EditorSidebarPanel.IMAGE_ATTRIBUTES;
  }

  /** Returns true if the panel can't be opened. {@code -Djvn.editor.allowMaintenanceTools=true} lifts the block. */
  static boolean isMaintenanceLaunchBlocked(EditorSidebarPanel panel) {
    return isUnderMaintenancePanel(panel) && !ALLOW_MAINTENANCE_TOOL_LAUNCHES;
  }

  /** Returns the tooltip for a panel under maintenance. A blank name is replaced by the panel's own. */
  static String maintenanceText(EditorSidebarPanel panel, String panelName) {
    String name = panelName == null || panelName.isBlank()
        ? panel != null ? panel.displayName() : "This tool"
        : panelName;
    String action = ALLOW_MAINTENANCE_TOOL_LAUNCHES
        ? "Launch override is enabled, but incomplete behavior is expected."
        : "Launch is disabled by default.";
    return name + " is under maintenance until " + MAINTENANCE_LATE_MAY_2026 + ". " + action;
  }

  /** Disables and labels a menu item whose panel can't be opened. Other items are left as they are. */
  static void disableMaintenanceMenuItem(MenuItem item, EditorSidebarPanel panel) {
    if (item == null || !isMaintenanceLaunchBlocked(panel)) return;
    item.setDisable(true);
    if (!item.getText().contains("Maintenance")) {
      item.setText(item.getText() + " (Maintenance)");
    }
  }

  /**
   * Creates moving warning stripes that fill {@code shell}, and clips the shell to its bounds. They only move while
   * they are in a scene.
   */
  static Canvas maintenanceChooserStripeCanvas(StackPane shell) {
    Canvas canvas = new Canvas();
    double period = MAINTENANCE_CHOOSER_STRIPE_WIDTH * 2.0;
    canvas.setMouseTransparent(true);
    canvas.setManaged(false);
    canvas.widthProperty().bind(shell.widthProperty().add(period * 2.0));
    canvas.heightProperty().bind(shell.heightProperty());
    canvas.setTranslateX(-period);

    Rectangle clip = new Rectangle();
    clip.widthProperty().bind(shell.widthProperty());
    clip.heightProperty().bind(shell.heightProperty());
    shell.setClip(clip);

    Runnable redraw = () -> drawMaintenanceChooserStripes(canvas);
    canvas.widthProperty().addListener(o -> redraw.run());
    canvas.heightProperty().addListener(o -> redraw.run());

    Timeline stripeAnimation = new Timeline(
        new KeyFrame(Duration.ZERO,
            new KeyValue(canvas.translateXProperty(), -period, Interpolator.LINEAR)),
        new KeyFrame(Duration.seconds(period / MAINTENANCE_CHOOSER_STRIPE_SPEED),
            new KeyValue(canvas.translateXProperty(), 0.0, Interpolator.LINEAR))
    );
    stripeAnimation.setCycleCount(Timeline.INDEFINITE);
    canvas.getProperties().put("maintenanceStripeAnimation", stripeAnimation);
    canvas.sceneProperty().addListener((obs, oldScene, newScene) -> {
      if (newScene == null) {
        stripeAnimation.stop();
        canvas.setTranslateX(-period);
      } else {
        redraw.run();
        stripeAnimation.playFromStart();
      }
    });
    if (canvas.getScene() != null) {
      redraw.run();
      stripeAnimation.playFromStart();
    }
    return canvas;
  }

  /** Draws one frame of the diagonal stripes over the whole canvas. */
  private static void drawMaintenanceChooserStripes(Canvas canvas) {
    if (canvas == null) return;
    double w = canvas.getWidth();
    double h = canvas.getHeight();
    if (w <= 0 || h <= 0) return;

    GraphicsContext gc = canvas.getGraphicsContext2D();
    gc.clearRect(0, 0, w, h);
    gc.setFill(MAINTENANCE_CHOOSER_TINT_COLOR);
    gc.fillRect(0, 0, w, h);

    double period = MAINTENANCE_CHOOSER_STRIPE_WIDTH * 2.0;
    gc.setFill(MAINTENANCE_CHOOSER_STRIPE_COLOR);
    for (double x = -h - period; x < w + period; x += period) {
      gc.fillPolygon(
          new double[]{x, x + MAINTENANCE_CHOOSER_STRIPE_WIDTH,
              x + MAINTENANCE_CHOOSER_STRIPE_WIDTH + h, x + h},
          new double[]{0, 0, h, h},
          4);
    }
  }

  /** Returns true if the tab's content is already covered by the notice. */
  static boolean isMaintenanceWrapped(Tab tab) {
    return tab != null && tab.getContent() instanceof MaintenanceOverlay;
  }
}
