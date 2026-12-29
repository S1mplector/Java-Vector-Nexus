package com.jvn.editor.ui;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import java.util.Locale;

/**
 * The editor's current color theme. It starts as the {@code jvn.editor.theme} system property or the {@code
 * JVN_EDITOR_THEME} environment variable says, or else dark. Windows that are already open must be passed to
 * {@code apply} again after a change.
 */
public final class EditorTheme {
  /** The available color themes. */
  public enum Theme {
    DARK,
    LIGHT
  }

  private static final String DARK_CSS_PATH = "/com/jvn/editor/editor.css";
  private static final String LIGHT_CSS_PATH = "/com/jvn/editor/editor-light.css";
  private static final String THEME_PROPERTY = "jvn.editor.theme";
  private static final String THEME_ENV = "JVN_EDITOR_THEME";

  private static Theme currentTheme = resolveInitialTheme();
  /** Path of the style sheet that was looked up last, so that it isn't searched for each window. */
  private static String cachedCssPath;
  private static String cachedCssUrl;

  static {
    javafx.stage.Window.getWindows().addListener((javafx.collections.ListChangeListener<javafx.stage.Window>) c -> {
      while (c.next()) {
        if (c.wasAdded()) {
          for (javafx.stage.Window window : c.getAddedSubList()) {
            if (window instanceof javafx.stage.PopupWindow && window.getClass().getName().contains("Tooltip")) {
              window.setOpacity(0.0);
              javafx.application.Platform.runLater(() -> {
                javafx.animation.Timeline timeline = new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.ZERO, new javafx.animation.KeyValue(window.opacityProperty(), 0.0)),
                    new javafx.animation.KeyFrame(javafx.util.Duration.millis(150), new javafx.animation.KeyValue(window.opacityProperty(), 1.0))
                );
                timeline.play();
              });
            }
          }
        }
      }
    });
  }

  private EditorTheme() {}

  /** Returns the theme from the system property or, without one, the environment variable. */
  private static Theme resolveInitialTheme() {
    String value = System.getProperty(THEME_PROPERTY);
    if (value == null || value.isBlank()) {
      value = System.getenv(THEME_ENV);
    }
    return parseTheme(value);
  }

  /** Returns the theme with a name. Anything but {@code light} means dark. */
  private static Theme parseTheme(String value) {
    if (value == null || value.isBlank()) return Theme.DARK;
    String normalized = value.trim().toLowerCase(Locale.ROOT);
    return normalized.equals("light") ? Theme.LIGHT : Theme.DARK;
  }

  private static String cssPath(Theme theme) {
    return theme == Theme.LIGHT ? LIGHT_CSS_PATH : DARK_CSS_PATH;
  }

  /** Returns whether a style sheet is one of the two themes, so that it can be replaced. */
  private static boolean isThemeStylesheet(String stylesheet) {
    if (stylesheet == null || stylesheet.isBlank()) return false;
    return stylesheet.contains(DARK_CSS_PATH) || stylesheet.contains(LIGHT_CSS_PATH);
  }

  /** Returns the address of a theme's style sheet, or an empty text if it is missing. */
  private static String cssUrl(Theme theme) {
    String path = cssPath(theme);
    if (cachedCssUrl != null && path.equals(cachedCssPath)) return cachedCssUrl;
    var url = EditorTheme.class.getResource(path);
    cachedCssPath = path;
    cachedCssUrl = (url == null) ? "" : url.toExternalForm();
    return cachedCssUrl;
  }

  /** Returns the address of the current theme's style sheet, or an empty string if it is missing. */
  public static String stylesheetUrl() {
    return cssUrl(currentTheme);
  }

  /** Returns the current theme. */
  public static Theme theme() {
    return currentTheme;
  }

  /** Sets the current theme; {@code null} for dark. This doesn't change open windows. */
  public static void setTheme(Theme theme) {
    Theme resolved = theme == null ? Theme.DARK : theme;
    if (resolved == currentTheme) return;
    currentTheme = resolved;
    cachedCssPath = null;
    cachedCssUrl = null;
  }

  /** Sets the current theme by name. Anything but {@code light} means dark. */
  public static void setTheme(String themeName) {
    setTheme(parseTheme(themeName));
  }

  // Keep the filter on the icon wrapper so hover effects on the artwork stay monochrome.
  /**
   * Returns a picture without its colors, in shades of gray. Effects on the picture itself still work and
   * become gray too. The result doesn't react to the mouse.
   */
  static Node graphiteGraphic(Node artwork) {
    StackPane graphic = new StackPane(artwork);
    graphic.setEffect(new ColorAdjust(0, -1, 0, 0));
    graphic.setMouseTransparent(true);
    return graphic;
  }

  /**
   * Replaces a scene's theme style sheet with the current one. The run console and game build windows are
   * always dark.
   */
  public static void apply(Scene scene) {
    if (scene == null) return;
    boolean graphite = scene.getRoot() instanceof RunConsoleView || scene.getRoot() instanceof GameBuildPublisherView;
    String css = cssUrl(graphite ? Theme.DARK : currentTheme);
    if (css.isEmpty()) return;
    scene.getStylesheets().removeIf(EditorTheme::isThemeStylesheet);
    if (!scene.getStylesheets().contains(css)) scene.getStylesheets().add(css);
  }

  /** Applies the current theme to the scene of a window. */
  public static void apply(Stage stage) {
    if (stage == null) return;
    apply(stage.getScene());
  }

  /** Applies the current theme to a dialog and returns that dialog. */
  public static <T extends Dialog<?>> T apply(T dialog) {
    if (dialog == null) return null;
    DialogPane pane = dialog.getDialogPane();
    String css = cssUrl(currentTheme);
    if (!css.isEmpty()) {
      pane.getStylesheets().removeIf(EditorTheme::isThemeStylesheet);
      if (!pane.getStylesheets().contains(css)) pane.getStylesheets().add(css);
    }
    if (!pane.getStyleClass().contains("jvn-dialog")) pane.getStyleClass().add("jvn-dialog");
    return dialog;
  }
}
