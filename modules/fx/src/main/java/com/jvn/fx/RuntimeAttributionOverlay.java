package com.jvn.fx;

import com.jvn.branding.EngineBranding;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The settings button and the engine's credit, which lie above every running game.
 *
 * <p>Both belong to the engine, so a project's menu layouts can't remove them. The button is at the upper
 * right. It opens the settings and leads back from them, and it is hidden while a menu has a settings item of
 * its own. The credit with the engine's logo is at the lower edge and only visible while the settings are open.
 * The height it covers is offered as a property, so that the game can leave that space free.
 *
 * <p>The overlay lets the pointer through wherever it draws nothing. For use on the JavaFX thread.
 */
public final class RuntimeAttributionOverlay extends StackPane {
  private static final Logger log = LoggerFactory.getLogger(RuntimeAttributionOverlay.class);
  /** Height in pixels that the credit takes at the lower edge while it is visible. */
  public static final double FOOTER_HEIGHT = 72;
  private static final String SHORTCUT_STYLE =
      "-fx-background-color: #303030; -fx-text-fill: white; -fx-padding: 8 14; -fx-font-size: 13px;";
  private static final String GLASS_SHORTCUT_STYLE =
      "-fx-background-color: linear-gradient(to bottom, #f8fcffe6, #b4d9efcc 48%, #79b4d9bd 50%, #d9f2ffe0);"
          + "-fx-border-color: #668eac; -fx-background-radius: 6px; -fx-border-radius: 6px;"
          + "-fx-text-fill: #183349; -fx-padding: 8 14; -fx-font-size: 13px;";
  private final SimpleDoubleProperty reservedHeight = new SimpleDoubleProperty(0);
  private boolean settingsOpen;
  private final HBox credit;
  private final Button settings;
  private final ImageView logo = new ImageView();

  /**
   * Creates the overlay and starts drawing the logo in the background.
   *
   * @param openSettings run by the button while the settings are closed
   * @param closeSettings run by the button while the settings are open
   */
  public RuntimeAttributionOverlay(Runnable openSettings, Runnable closeSettings) {
    this(openSettings, closeSettings, loadLogo());
  }

  /**
   * Creates the overlay with a logo that may still be loading. This is separate so that tests can provide the
   * logo.
   *
   * @param openSettings run by the button while the settings are closed
   * @param closeSettings run by the button while the settings are open
   * @param logoImage gives the logo when it is ready, or {@code null} if there is none
   */
  RuntimeAttributionOverlay(
      Runnable openSettings, Runnable closeSettings, CompletableFuture<Image> logoImage) {
    setPickOnBounds(false);
    settings = new Button("Settings");
    settings.setId("jvn-runtime-settings");
    settings.setAccessibleText("Open game settings");
    settings.setStyle(SHORTCUT_STYLE);
    logo.setFitWidth(100); logo.setFitHeight(50); logo.setPreserveRatio(true);
    logo.setAccessibleText("JVN");
    Label prefix = new Label("Made with"); Label version = new Label("(" + EngineBranding.version() + ")");
    for (Label label : new Label[] {prefix, version})
      label.setStyle("-fx-text-fill: white; -fx-font-size: 15px;");
    credit = new HBox(9, prefix, logo, version);
    credit.setId("jvn-settings-credit"); credit.setAlignment(Pos.CENTER);
    credit.setAccessibleText(EngineBranding.accessibleCredit());
    credit.setStyle("-fx-background-color: #202020; -fx-opacity: 1;");
    credit.setMinHeight(FOOTER_HEIGHT); credit.setMaxHeight(FOOTER_HEIGHT);
    credit.setPickOnBounds(true);
    credit.setVisible(false); credit.setManaged(false);
    StackPane.setAlignment(settings, Pos.TOP_RIGHT); StackPane.setMargin(settings, new Insets(8));
    StackPane.setAlignment(credit, Pos.BOTTOM_CENTER);
    settings.setOnAction(event -> { if (settingsOpen) closeSettings.run(); else openSettings.run(); });
    getChildren().addAll(credit, settings);
    if (logoImage != null) logoImage.thenAccept(image -> Platform.runLater(() -> {
      logo.setImage(image);
      updateCredit();
    }));
  }

  /** Draws the logo in the background, because it takes about half a second. */
  static CompletableFuture<Image> loadLogo() {
    var result = new CompletableFuture<Image>();
    Thread.ofPlatform().daemon().name("jvn-credit-logo").start(() -> {
      try {
        result.complete(SwingFXUtils.toFXImage(EngineBranding.settingsLogo(), null));
      } catch (Throwable ex) {
        log.error("Could not draw the engine credit logo", ex);
        result.completeExceptionally(ex);
      }
    });
    return result;
  }

  /** Sets whether the button is drawn in the glass style. */
  public void setGlassShortcut(boolean glass) {
    settings.setStyle(glass ? GLASS_SHORTCUT_STYLE : SHORTCUT_STYLE);
  }

  /** Returns the height at the bottom that the credit covers, 0 while it is hidden. */
  public ReadOnlyDoubleProperty reservedHeightProperty() { return reservedHeight; }
  /** Shows the overlay for a menu without a settings item of its own. */
  public void showSettingsCredit(boolean visible) {
    showSettingsCredit(visible, false);
  }

  /**
   * Updates the button and credit. The button leads to the settings or, if they are open, back.
   *
   * @param settingsOpen whether the settings are open
   * @param hasDockSettings whether the menu has its own settings item, so that the button is hidden
   */
  public void showSettingsCredit(boolean settingsOpen, boolean hasDockSettings) {
    this.settingsOpen = settingsOpen;
    updateCredit();
    boolean showShortcut = settingsOpen || !hasDockSettings;
    settings.setVisible(showShortcut);
    settings.setManaged(showShortcut);
    settings.setText(settingsOpen ? "Back" : "Settings");
    settings.setAccessibleText(settingsOpen ? "Close game settings" : "Open game settings");
    toFront();
  }

  /**
   * Shows the credit and reserves its space, but only while the settings are open and the logo is ready.
   * Otherwise both are taken back.
   */
  private void updateCredit() {
    boolean visible = settingsOpen && logo.getImage() != null;
    credit.setVisible(visible);
    credit.setManaged(visible);
    reservedHeight.set(visible ? FOOTER_HEIGHT : 0);
  }
}
