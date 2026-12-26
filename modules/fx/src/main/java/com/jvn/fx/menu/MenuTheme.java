package com.jvn.fx.menu;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.menu.config.MenuActionType;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuLayoutSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import com.jvn.core.text.TextValues;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Theme configuration for menus (Main, Settings, Load, Save).
 * Values are loaded from config/menu/menu.theme when available, with
 * legacy fallbacks for older projects.
 */
public class MenuTheme {
  private static final Logger log = LoggerFactory.getLogger(MenuTheme.class);
  public static final String TUTORIAL_TITLE_ART = "assets/tutorial/ginger-autumn.jpg";
  public static final String TUTORIAL_GUIDEBOOK = "assets/tutorial/icons/guidebook.svg";
  public static final String TUTORIAL_SUBTITLE = "Build your first visual novel";
  public static final String TUTORIAL_HINT = "Hover over the icons or use the arrow keys";
  public static final String TUTORIAL_TITLE_MUSIC = "assets/tutorial/zephiramusic-lofi-focus-606303.mp3";
  private static final double TUTORIAL_VISUALIZER_OPACITY = .18;
  private static final String LEGACY_TUTORIAL_BACKGROUND = "assets/tutorial/white.png";

  // Colors
  private Color backgroundColor = Color.rgb(10, 12, 18);
  private Color titleColor = Color.WHITE;
  private Color itemColor = Color.LIGHTGRAY;
  private Color itemSelectedColor = Color.YELLOW;
  private Color hintColor = Color.rgb(200, 200, 200, 0.8);
  private Color accentColor = Color.YELLOW;

  // Fonts
  private String titleFontFamily = "Arial";
  private FontWeight titleFontWeight = FontWeight.BOLD;
  private int titleFontSize = 32;

  private String itemFontFamily = "Arial";
  private FontWeight itemFontWeight = FontWeight.NORMAL;
  private int itemFontSize = 20;

  private String hintFontFamily = "Arial";
  private FontWeight hintFontWeight = FontWeight.NORMAL;
  private int hintFontSize = 14;
  
  // Layout and formatting
  private double titleY = 60.0; // if <1 treat as fraction of height
  private double listYStart = 0.35; // fraction of height
  private double lineHeight = 40.0; // pixels
  // Item prefixes
  private String itemPrefix = "  ";
  private String itemSelectedPrefix = "> ";
  // Hints (main menu only)
  private String mainHintsText = null;

  // Labels
  private String titleText = null; // default: Localization t("app.title")
  private String labelNewGame = null; // default localization
  private String labelLoad = null;
  private String labelSettings = null;
  private String labelQuit = null;

  private boolean dockPresentation;
  private boolean tutorialDock;
  private boolean aeroBackdrop;
  private boolean dockShowsEngineVersion;
  private Color dockAccentColor = Color.web("#E8AC81");
  private String dockTitleFontFamily;
  private boolean aeroGlass;
  private boolean paperMenus;
  private boolean whiteSubmenus;
  private boolean legacyTutorialBackground;
  private String secondaryMenuPortrait;
  private boolean menuMotion = true;
  private String titleImageEffect;

  // Title screen assets
  private String backgroundImagePath = null; // path to background image
  private double backgroundImageOpacity = 1.0;
  private double backgroundVisualizerOpacity;
  private String logoImagePath = null; // path to logo/title image
  private String bgmPath = null; // path to background music
  private boolean continueBgmInGame;
  private double logoX = 0.5; // logo X position (fraction of width, 0.5 = centered)
  private double logoY = 0.15; // logo Y position (fraction of height)
  private double logoScale = 1.0; // logo scale factor
  private double bgmVolume = 0.7; // title screen BGM volume
  private boolean logoShadow = true; // draw shadow behind logo

  // In-game menu overlay assets
  private Color gameplayDimColor = Color.rgb(0, 0, 0, 0.50);
  private String gameplayPanelImagePath = null;
  private String gameplayLogoImagePath = null;
  private double gameplayPanelScale = 1.0;
  private double gameplayLogoScale = 0.25;

  /** Returns a new theme with the engine's defaults. */
  public static MenuTheme defaults() { return new MenuTheme(); }

  /** Loads the running game's theme. */
  public static MenuTheme fromAssets() {
    AssetCatalog cat = new AssetCatalog();
    return fromAssets(cat, MenuProfileLoader.load(cat));
  }

  /**
   * Loads a theme from these assets. What its file doesn't set comes from the menu profile. A file that can't
   * be read is skipped with a warning.
   *
   * @param profile provides the styles; may be {@code null}
   */
  public static MenuTheme fromAssets(AssetCatalog cat, MenuProfile profile) {
    MenuTheme t = fromMenuProfile(profile);
    String[] candidates = new String[] {
        "config/menu/theme/menu.theme",
        "config/menu/menu.theme",
        "config/menu.theme",
        "menu.theme"
    };
    for (String candidate : candidates) {
      if (!cat.exists(AssetType.SCRIPT, candidate)) continue;
      try (InputStream in = cat.open(AssetType.SCRIPT, candidate)) {
        if (in == null) continue;
        Properties p = new Properties();
        p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        t.apply(p);
        break;
      } catch (Exception e) {
        log.warn("Could not read menu theme {}: {}", candidate, e.toString());
      }
    }
    return t;
  }

  private static MenuTheme fromMenuProfile(MenuProfile profile) {
    MenuTheme out = new MenuTheme();
    if (profile == null) return out;

    MenuScreenSpec screen = profile.screen(profile.defaultScreenId());
    if (screen == null) return out;
    MenuLayoutSpec layout = profile.layout(screen.layoutId());
    MenuStyleSpec style = profile.style(screen.defaultStyleId());

    if (layout != null) {
      out.listYStart = layout.listYStart();
      out.lineHeight = layout.lineHeight();
      if (layout.titleY() != null) out.titleY = layout.titleY();
    }

    if (style != null) {
      out.itemColor = parseColor(style.itemColor(), out.itemColor);
      out.itemSelectedColor = parseColor(style.itemSelectedColor(), out.itemSelectedColor);
      out.itemPrefix = valueOr(style.itemPrefix(), out.itemPrefix);
      out.itemSelectedPrefix = valueOr(style.itemSelectedPrefix(), out.itemSelectedPrefix);
      out.itemFontFamily = valueOr(style.itemFontFamily(), out.itemFontFamily);
      out.itemFontWeight = parseWeight(style.itemFontWeight(), out.itemFontWeight);
      if (style.itemFontSize() != null && style.itemFontSize() > 0) out.itemFontSize = style.itemFontSize();
    }

    out.titleText = valueOr(screen.titleText(), out.titleText);
    out.mainHintsText = valueOr(screen.hintsText(), out.mainHintsText);
    for (MenuItemSpec item : screen.items()) {
      if (item == null || item.label() == null || item.label().isBlank()) continue;
      if (item.action().type() == MenuActionType.NEW_GAME) out.labelNewGame = item.label();
      if (item.action().type() == MenuActionType.LOAD_MENU) out.labelLoad = item.label();
      if (item.action().type() == MenuActionType.SETTINGS_MENU) out.labelSettings = item.label();
      if (item.action().type() == MenuActionType.QUIT) out.labelQuit = item.label();
    }
    return out;
  }

  private static String valueOr(String value, String fallback) {
    if (value == null || value.isBlank()) return fallback;
    return value;
  }

  /**
   * Changes the values that the properties set. Those that can't be read stay as they are. {@code null} is
   * ignored.
   */
  public void apply(Properties p) {
    if (p == null) return;
    // Colors
    backgroundColor = parseColor(p.getProperty("backgroundColor"), backgroundColor);
    titleColor = parseColor(p.getProperty("titleColor"), titleColor);
    itemColor = parseColor(p.getProperty("itemColor"), itemColor);
    itemSelectedColor = parseColor(p.getProperty("itemSelectedColor"), itemSelectedColor);
    hintColor = parseColor(p.getProperty("hintColor"), hintColor);
    accentColor = parseColor(p.getProperty("accentColor"), accentColor);

    // Fonts
    titleFontFamily = p.getProperty("titleFontFamily", titleFontFamily);
    titleFontWeight = parseWeight(p.getProperty("titleFontWeight"), titleFontWeight);
    titleFontSize = parseInt(p.getProperty("titleFontSize"), titleFontSize);

    itemFontFamily = p.getProperty("itemFontFamily", itemFontFamily);
    itemFontWeight = parseWeight(p.getProperty("itemFontWeight"), itemFontWeight);
    itemFontSize = parseInt(p.getProperty("itemFontSize"), itemFontSize);

    hintFontFamily = p.getProperty("hintFontFamily", hintFontFamily);
    hintFontWeight = parseWeight(p.getProperty("hintFontWeight"), hintFontWeight);
    hintFontSize = parseInt(p.getProperty("hintFontSize"), hintFontSize);

    // Layout and formatting
    titleY = TextValues.parseDouble(p.getProperty("titleY"), titleY);
    listYStart = TextValues.parseDouble(p.getProperty("listYStart"), listYStart);
    lineHeight = TextValues.parseDouble(p.getProperty("lineHeight"), lineHeight);
    itemPrefix = p.getProperty("itemPrefix", itemPrefix);
    itemSelectedPrefix = p.getProperty("itemSelectedPrefix", itemSelectedPrefix);
    mainHintsText = emptyToNull(p.getProperty("hintsText"));

    // Labels
    titleText = emptyToNull(p.getProperty("titleText"));
    labelNewGame = emptyToNull(p.getProperty("label.new"));
    labelLoad = emptyToNull(p.getProperty("label.load"));
    labelSettings = emptyToNull(p.getProperty("label.settings"));
    labelQuit = emptyToNull(p.getProperty("label.quit"));

    // Title screen assets
    backgroundImagePath = emptyToNull(p.getProperty("backgroundImage"));
    dockPresentation = "dock".equalsIgnoreCase(p.getProperty("mainMenuPresentation", "list"));
    String secondaryPresentation = p.getProperty("secondaryMenuPresentation");
    legacyTutorialBackground = dockPresentation && "paper".equalsIgnoreCase(secondaryPresentation)
        && LEGACY_TUTORIAL_BACKGROUND.equals(backgroundImagePath)
        && "assets/tutorial/CaveatBrush-Regular.ttf".equals(titleFontFamily);
    whiteSubmenus = "white".equalsIgnoreCase(secondaryPresentation) || legacyTutorialBackground;
    paperMenus = whiteSubmenus || "paper".equalsIgnoreCase(secondaryPresentation);
    secondaryMenuPortrait = p.getProperty("secondaryMenuPortrait");
    if (legacyTutorialBackground) backgroundImagePath = TUTORIAL_TITLE_ART;
    boolean builtIn = "aero".equalsIgnoreCase(p.getProperty("tutorialBackdrop"));
    tutorialDock = dockPresentation && whiteSubmenus && (builtIn || TUTORIAL_TITLE_ART.equals(backgroundImagePath))
        && "assets/tutorial/CaveatBrush-Regular.ttf".equals(titleFontFamily);
    dockAccentColor = parseColor(p.getProperty("dockAccentColor"), Color.web("#E8AC81"));
    dockTitleFontFamily = valueOr(p.getProperty("dockTitleFontFamily"), tutorialDock ? "Serif" : titleFontFamily);
    dockShowsEngineVersion = parseBool(p.getProperty("dockShowEngineVersion"), tutorialDock);
    aeroGlass = parseBool(p.getProperty("aeroGlass"), tutorialDock);
    aeroBackdrop = tutorialDock && aeroGlass && (builtIn || !p.containsKey("tutorialBackdrop"));
    if (tutorialDock && aeroGlass && dockAccentColor.equals(Color.web("#E8AC81"))) dockAccentColor = Color.web("#168ad3");
    double opacity = TextValues.parseDouble(p.getProperty("backgroundImageOpacity"), legacyTutorialBackground ? .60 : 1.0);
    if (aeroBackdrop && !builtIn && opacity == .60) opacity = 1;
    backgroundImageOpacity = Double.isFinite(opacity) ? Math.clamp(opacity, 0.0, 1.0) : 1.0;
    double visualizerOpacity = TextValues.parseDouble(p.getProperty("backgroundVisualizerOpacity"),
        tutorialDock ? TUTORIAL_VISUALIZER_OPACITY : 0.0);
    backgroundVisualizerOpacity = Double.isFinite(visualizerOpacity) ? Math.clamp(visualizerOpacity, 0.0, 1.0) : 0.0;
    menuMotion = parseBool(p.getProperty("menuMotion"), true);
    titleImageEffect = emptyToNull(p.getProperty("titleImageEffect"));
    logoImagePath = emptyToNull(p.getProperty("logoImage"));
    bgmPath = emptyToNull(p.getProperty("bgm", tutorialDock ? TUTORIAL_TITLE_MUSIC : ""));
    continueBgmInGame = parseBool(p.getProperty("continueBgmInGame"), tutorialDock);
    logoX = TextValues.parseDouble(p.getProperty("logoX"), logoX);
    logoY = TextValues.parseDouble(p.getProperty("logoY"), logoY);
    logoScale = TextValues.parseDouble(p.getProperty("logoScale"), logoScale);
    bgmVolume = TextValues.parseDouble(p.getProperty("bgmVolume"), tutorialDock ? Double.NaN : bgmVolume);
    logoShadow = parseBool(p.getProperty("logoShadow"), logoShadow);

    gameplayDimColor = parseColor(p.getProperty("gameplayDimColor"), gameplayDimColor);
    gameplayPanelImagePath = emptyToNull(p.getProperty("gameplayPanelImage"));
    gameplayLogoImagePath = emptyToNull(p.getProperty("gameplayLogoImage"));
    gameplayPanelScale = Math.max(0.05, TextValues.parseDouble(p.getProperty("gameplayPanelScale"), gameplayPanelScale));
    gameplayLogoScale = Math.max(0.05, TextValues.parseDouble(p.getProperty("gameplayLogoScale"), gameplayLogoScale));
  }

  private static boolean parseBool(String s, boolean def) {
    if (s == null || s.isBlank()) return def;
    String t = s.trim().toLowerCase(Locale.ROOT);
    if ("true".equals(t) || "yes".equals(t) || "1".equals(t)) return true;
    if ("false".equals(t) || "no".equals(t) || "0".equals(t)) return false;
    return def;
  }

  private static String emptyToNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s; }

  private static int parseInt(String s, int def) {
    try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
  }

  private static FontWeight parseWeight(String s, FontWeight def) {
    if (s == null) return def;
    try {
      return FontWeight.valueOf(s.trim().toUpperCase(Locale.ROOT));
    } catch (Exception e) {
      return def;
    }
  }

  private static Color parseColor(String s, Color def) {
    if (s == null || s.isBlank()) return def;
    String t = s.trim();
    try {
      if (t.startsWith("#")) {
        String hex = t.substring(1);
        if (hex.length() == 6) {
          int r = Integer.parseInt(hex.substring(0,2), 16);
          int g = Integer.parseInt(hex.substring(2,4), 16);
          int b = Integer.parseInt(hex.substring(4,6), 16);
          return Color.rgb(r, g, b);
        } else if (hex.length() == 8) {
          int a = Integer.parseInt(hex.substring(0,2), 16);
          int r = Integer.parseInt(hex.substring(2,4), 16);
          int g = Integer.parseInt(hex.substring(4,6), 16);
          int b = Integer.parseInt(hex.substring(6,8), 16);
          return Color.rgb(r, g, b, a / 255.0);
        }
      } else if (t.toLowerCase(Locale.ROOT).startsWith("rgb")) {
        // rgb(r,g,b) or rgba(r,g,b,a) in 0..1 floats
        int lp = t.indexOf('(');
        int rp = t.indexOf(')');
        if (lp >= 0 && rp > lp) {
          String[] parts = t.substring(lp+1, rp).split(",");
          double r = Double.parseDouble(parts[0].trim());
          double g = Double.parseDouble(parts[1].trim());
          double b = Double.parseDouble(parts[2].trim());
          double a = parts.length >= 4 ? Double.parseDouble(parts[3].trim()) : 1.0;
          if (r > 1 || g > 1 || b > 1 || a > 1) {
            // interpret as 0..255 if >1
            return Color.rgb((int)r, (int)g, (int)b, a > 1 ? (a/255.0) : a);
          }
          return Color.color(r, g, b, a);
        }
      }
    } catch (Exception ignored) {
      // reason: malformed color string in theme properties; return default color
    }
    return def;
  }

  /** Returns the color behind the menus. */
  public Color getBackgroundColor() { return backgroundColor; }
  /** Returns the text color of titles. */
  public Color getTitleColor() { return titleColor; }
  /** Returns the text color of items that aren't selected. */
  public Color getItemColor() { return itemColor; }
  /** Returns the text color of the selected item. */
  public Color getItemSelectedColor() { return itemSelectedColor; }
  /** Returns the text color of hints. */
  public Color getHintColor() { return hintColor; }
  /** Returns the accent color. */
  public Color getAccentColor() { return accentColor; }

  /** Returns the font family set for titles. {@link #getTitleFont()} can use another one in the glass style. */
  public String getTitleFontFamily() { return titleFontFamily; }
  /** Returns the font size of titles. */
  public int getTitleFontSize() { return titleFontSize; }
  /** Returns the font of titles, as a new object on each call. */
  public Font getTitleFont() { return Font.font(interfaceFontFamily(titleFontFamily), titleFontWeight, titleFontSize); }
  /** Returns the font of items, as a new object on each call. */
  public Font getItemFont() { return Font.font(interfaceFontFamily(itemFontFamily), itemFontWeight, itemFontSize); }
  /** Returns the font of hints, as a new object on each call. */
  public Font getHintFont() { return Font.font(interfaceFontFamily(hintFontFamily), hintFontWeight, hintFontSize); }

  /** Returns the vertical position of titles in pixels, or as a fraction of the height if it is below 1. */
  public double getTitleY() { return titleY; }
  /** Returns where the list of items begins, as a fraction of the height. */
  public double getListYStart() { return listYStart; }
  /** Returns the height of an item in pixels. */
  public double getLineHeight() { return lineHeight; }
  /** Returns the text before items that aren't selected. */
  public String getItemPrefix() { return itemPrefix; }
  /** Returns the text before the selected item. */
  public String getItemSelectedPrefix() { return itemSelectedPrefix; }
  /** Returns the hints of the main menu, or {@code null} for the default ones. */
  public String getMainHintsText() { return mainHintsText; }

  /** Returns the title of the main menu, or {@code null} for the localized name of the game. */
  public String getTitleText() { return titleText; }
  /** Returns the label of the item for a new game, or {@code null} for the localized one. */
  public String getLabelNewGame() { return labelNewGame; }
  /** Returns the label of the item for loading, or {@code null} for the localized one. */
  public String getLabelLoad() { return labelLoad; }
  /** Returns the label of the settings item, or {@code null} for the localized one. */
  public String getLabelSettings() { return labelSettings; }
  /** Returns the label of the item for quitting, or {@code null} for the localized one. */
  public String getLabelQuit() { return labelQuit; }

  // Title screen asset getters
  /** Returns the path of the title screen's background image, or {@code null} for none. */
  public String getBackgroundImagePath() { return backgroundImagePath; }
  /** Returns the opacity of the title screen's background image, 0 through 1. */
  public double getBackgroundImageOpacity() { return backgroundImageOpacity; }
  /** Returns the opacity of the music visualizer behind the title screen, 0 through 1. 0 hides it. */
  public double getBackgroundVisualizerOpacity() { return backgroundVisualizerOpacity; }
  /** Returns whether the menus after the title screen have the paper look. It is also true for white menus. */
  public boolean usesPaperMenus() { return paperMenus; }
  /** Returns whether the menus after the title screen are the white variant of the paper look. */
  public boolean usesWhiteSubmenus() { return whiteSubmenus; }
  boolean useAeroBackdrop(String screenAsset) {
    return aeroBackdrop && (backgroundImagePath == null || TUTORIAL_TITLE_ART.equals(backgroundImagePath))
        && (screenAsset == null || screenAsset.isBlank() || TUTORIAL_TITLE_ART.equals(screenAsset)
            || legacyTutorialBackground && LEGACY_TUTORIAL_BACKGROUND.equals(screenAsset));
  }

  String fadedTitleImage(String screenAsset) {
    if (legacyTutorialBackground && LEGACY_TUTORIAL_BACKGROUND.equals(screenAsset)) return backgroundImagePath;
    if (backgroundImageOpacity >= 1.0) return null;
    return screenAsset == null || screenAsset.isBlank() || screenAsset.equals(backgroundImagePath)
        ? backgroundImagePath : null;
  }
  /**
   * Returns the path of the character image beside the menus after the title screen, or {@code null} for none.
   */
  public String getSecondaryMenuPortrait() { return secondaryMenuPortrait; }
  /** Returns whether the main menu shows its items as a dock of icons instead of a list. */
  public boolean isDockPresentation() { return dockPresentation; }
  /** Returns whether the main menu is the dock of the guided tutorial. */
  public boolean isTutorialDock() { return tutorialDock; }
  /**
   * Returns the tutorial's icon for a menu item, or {@code null} if it has none.
   *
   * @param itemId id of the menu item, not {@code null}
   */
  public static String tutorialDockIcon(String itemId) {
    String file = switch (itemId) {
      case "new_game" -> "new_entry";
      case "continue", "load" -> "open_folder";
      case "settings" -> "settings";
      case "quit" -> "exit";
      default -> null;
    };
    return file == null ? null : "assets/tutorial/icons/" + file + ".png";
  }
  /** Like {@link #tutorialDockIcon}, for the glass style. */
  public static String tutorialAeroIcon(String itemId) {
    String icon = tutorialDockIcon(itemId);
    return icon == null ? null : icon.replace(".png", ".svg");
  }

  String dockIconPath(String id, String configured) {
    String original = tutorialDockIcon(id);
    if (configured != null && !configured.equals(original)) return configured;
    return usesAeroGlass() ? tutorialAeroIcon(id) : original;
  }

  /** Like {@link #tutorialDockIcon}, for the watercolor background behind the icon. */
  public static String tutorialWashIcon(String itemId) {
    String icon = tutorialDockIcon(itemId);
    return icon == null ? null : icon.replace(".png", "-wash.png");
  }
  /** Returns the accent color of the dock. */
  public Color getDockAccentColor() { return dockAccentColor; }
  /** Returns the font family of the title above the dock. */
  public String getDockTitleFontFamily() { return valueOr(dockTitleFontFamily, titleFontFamily); }
  /** Returns whether the dock shows the version of the engine. */
  public boolean showsEngineVersionOnDock() { return dockShowsEngineVersion; }
  /** Returns whether menus are drawn in the glass style. */
  public boolean usesAeroGlass() { return aeroGlass; }
  /**
   * Returns the font family for interface text: the title font in the glass style and the fallback
   * otherwise.
   */
  public String interfaceFontFamily(String fallback) { return aeroGlass ? getDockTitleFontFamily() : fallback; }
  /** Returns whether menus are animated. */
  public boolean isMenuMotion() { return menuMotion; }
  /** Returns the id of the effect on the title image, or {@code null} for none. */
  public String getTitleImageEffect() { return titleImageEffect; }
  /** Returns the path of the title screen's logo, or {@code null} for none. */
  public String getLogoImagePath() { return logoImagePath; }
  /** Returns the path of the title music, or {@code null} for none. */
  public String getBgmPath() { return bgmPath; }
  /** Returns the title music if it goes on into the game, or {@code null} if it doesn't. */
  public String getSharedBgmPath() { return continueBgmInGame ? bgmPath : null; }
  /** Returns the horizontal center of the logo as a fraction of the width. */
  public double getLogoX() { return logoX; }
  /** Returns the top edge of the logo as a fraction of the height. */
  public double getLogoY() { return logoY; }
  /** Returns the factor by which the logo image is enlarged. */
  public double getLogoScale() { return logoScale; }
  /** Returns the volume of the title music, or {@code NaN} for the volume that the player chose. */
  public double getBgmVolume() { return bgmVolume; }
  /** Returns whether the logo has a shadow. */
  public boolean isLogoShadow() { return logoShadow; }
  /** Returns the color drawn over the game behind a menu that is opened while playing. */
  public Color getGameplayDimColor() { return gameplayDimColor; }
  /** Returns the path of the panel behind menus opened while playing, or {@code null} for none. */
  public String getGameplayPanelImagePath() { return gameplayPanelImagePath; }
  /** Returns the path of the logo on menus opened while playing, or {@code null} for none. */
  public String getGameplayLogoImagePath() { return gameplayLogoImagePath; }
  /** Returns the factor by which the panel image is enlarged, at least 0.05. */
  public double getGameplayPanelScale() { return gameplayPanelScale; }
  /** Returns the factor by which the logo on menus opened while playing is enlarged, at least 0.05. */
  public double getGameplayLogoScale() { return gameplayLogoScale; }
}
