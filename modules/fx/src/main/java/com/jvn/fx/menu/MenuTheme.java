package com.jvn.fx.menu;

import static com.jvn.fx.menu.MenuColors.parseColor;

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
 * The look of the menus: colors, fonts, positions, texts, and the pictures and music of the title screen.
 *
 * <p>A theme starts with the engine's defaults, takes over what the project's {@link MenuProfile} says, and is
 * then changed by the file {@code menu.theme}. {@link MenuRenderer} reads it for every frame. Some of the
 * values only matter for the dock menu and the glass style of the guided tutorial, which is recognized by its
 * settings.
 *
 * <p>What happens to a value that the theme file doesn't set depends on its kind:
 * <ul>
 * <li>Colors, fonts, positions, sizes and item prefixes stay as they are, also if the text can't be read.
 * <li>Title, hints, labels, pictures and title music are removed. Texts then come from the menu or the
 * translation.
 * <li>The settings of the dock, the glass style and the title background go back to their defaults, which
 * differ for the guided tutorial.
 * </ul>
 */
public class MenuTheme {
  private static final Logger log = LoggerFactory.getLogger(MenuTheme.class);
  /** Legacy artwork path used to recognize earlier tutorial projects. */
  public static final String TUTORIAL_TITLE_ART = "assets/tutorial/ginger-autumn.jpg";
  /** Artwork and music copied into new guided tutorials. */
  public static final String AUTUMN_ART = "assets/tutorial/autumn-hill.png";
  public static final String AUTUMN_MUSIC = "assets/tutorial/light-between-leaves.mp3";
  /** Icon of the guide book in the guided tutorial. */
  public static final String TUTORIAL_GUIDEBOOK = "assets/tutorial/icons/guidebook.svg";
  /** Line below the title in the guided tutorial. */
  public static final String TUTORIAL_SUBTITLE = "Build your first visual novel";
  /** Hint on how to use the dock in the guided tutorial. */
  public static final String TUTORIAL_HINT = "Hover over the icons or use the arrow keys";
  /** Default music of earlier dock-based tutorials. */
  public static final String TUTORIAL_TITLE_MUSIC = "assets/tutorial/zephiramusic-lofi-focus-606303.mp3";
  /** How strongly the music display shows on the tutorial's title screen, from 0 to 1. */
  private static final double TUTORIAL_VISUALIZER_OPACITY = .18;
  /**
   * Background of tutorials made with earlier versions. {@link #apply} replaces it with the current title
   * picture.
   */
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
  private boolean woodlandTitle;
  private MenuSounds sounds = new MenuSounds(new Properties(), System::nanoTime);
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
  private int storyEntryFadeMs;
  private String titleImageEffect;

  // Title screen assets
  private String backgroundImagePath = null; // path to background image
  private double backgroundImageOpacity = 1.0;
  private double backgroundBlurRadius;
  private double backgroundVisualizerOpacity;
  private String logoImagePath = null; // path to logo/title image
  private String bgmPath = null; // path to background music
  private boolean continueBgmInGame;
  private int bgmFadeInMs;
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
   * Loads a theme from these assets. The menu profile gives the first values, and the theme file then changes
   * them as described for this class. That also means that title, hints and labels of the profile are lost when
   * a theme file exists that doesn't set them.
   *
   * <p>The file is searched at {@code config/menu/theme/menu.theme}, {@code config/menu/menu.theme},
   * {@code config/menu.theme} and {@code menu.theme}, and only the first one is used. A file that can't be read
   * is skipped with a warning.
   *
   * @param cat assets to search
   * @param profile provides the first values; may be {@code null}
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

  /**
   * Creates a theme with the values of the profile's default screen: list position, item style, title, hints,
   * and the labels of the usual four items. Whatever is missing keeps the engine's default.
   */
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

  /** Returns the value, or the fallback if it is blank or {@code null}. */
  private static String valueOr(String value, String fallback) {
    if (value == null || value.isBlank()) return fallback;
    return value;
  }

  /**
   * Applies the contents of a theme file. A value that the properties don't set isn't always kept: some are
   * removed or go back to their defaults, as listed in the description of this class.
   *
   * @param p contents of the theme file; {@code null} changes nothing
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
    sounds = new MenuSounds(p, System::nanoTime);
    woodlandTitle = "woodland".equalsIgnoreCase(p.getProperty("mainMenuPresentation"));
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
    double blur = TextValues.parseDouble(p.getProperty("backgroundBlurRadius"), 0);
    backgroundBlurRadius = Double.isFinite(blur) ? Math.clamp(blur, 0, 63) : 0;
    double visualizerOpacity = TextValues.parseDouble(p.getProperty("backgroundVisualizerOpacity"),
        tutorialDock ? TUTORIAL_VISUALIZER_OPACITY : 0.0);
    backgroundVisualizerOpacity = Double.isFinite(visualizerOpacity) ? Math.clamp(visualizerOpacity, 0.0, 1.0) : 0.0;
    menuMotion = parseBool(p.getProperty("menuMotion"), true);
    storyEntryFadeMs = Math.clamp(parseInt(p.getProperty("storyEntryFadeMs"), 0), 0, 5000);
    titleImageEffect = emptyToNull(p.getProperty("titleImageEffect"));
    logoImagePath = emptyToNull(p.getProperty("logoImage"));
    bgmPath = emptyToNull(p.getProperty("bgm", tutorialDock ? TUTORIAL_TITLE_MUSIC : ""));
    bgmFadeInMs = Math.clamp(parseInt(p.getProperty("bgmFadeInMs"), 0), 0, 30_000);
    continueBgmInGame = parseBool(p.getProperty("continueBgmInGame"), tutorialDock);
    logoX = TextValues.parseDouble(p.getProperty("logoX"), logoX);
    logoY = TextValues.parseDouble(p.getProperty("logoY"), logoY);
    logoScale = TextValues.parseDouble(p.getProperty("logoScale"), logoScale);
    bgmVolume = TextValues.parseDouble(p.getProperty("bgmVolume"), isTutorialMenu() ? Double.NaN : bgmVolume);
    logoShadow = parseBool(p.getProperty("logoShadow"), logoShadow);

    gameplayDimColor = parseColor(p.getProperty("gameplayDimColor"), gameplayDimColor);
    gameplayPanelImagePath = emptyToNull(p.getProperty("gameplayPanelImage"));
    gameplayLogoImagePath = emptyToNull(p.getProperty("gameplayLogoImage"));
    gameplayPanelScale = Math.max(0.05, TextValues.parseDouble(p.getProperty("gameplayPanelScale"), gameplayPanelScale));
    gameplayLogoScale = Math.max(0.05, TextValues.parseDouble(p.getProperty("gameplayLogoScale"), gameplayLogoScale));
  }

  /**
   * Reads {@code true}, {@code yes} or {@code 1}, or their opposites, in any case. Other text gives the
   * default.
   */
  private static boolean parseBool(String s, boolean def) {
    if (s == null || s.isBlank()) return def;
    String t = s.trim().toLowerCase(Locale.ROOT);
    if ("true".equals(t) || "yes".equals(t) || "1".equals(t)) return true;
    if ("false".equals(t) || "no".equals(t) || "0".equals(t)) return false;
    return def;
  }

  /** Returns the text unchanged, or {@code null} if it is blank. */
  private static String emptyToNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s; }

  /** Reads a whole number, or returns the default if there is none. */
  private static int parseInt(String s, int def) {
    try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
  }

  /** Reads the name of a font weight such as {@code bold}, in any case. Unknown names give the default. */
  private static FontWeight parseWeight(String s, FontWeight def) {
    if (s == null) return def;
    try {
      return FontWeight.valueOf(s.trim().toUpperCase(Locale.ROOT));
    } catch (Exception e) {
      return def;
    }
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
  String getItemFontFamily() { return itemFontFamily; }
  int getItemFontSize() { return itemFontSize; }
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
  /** Gaussian blur radius in pixels of the title artwork, before the labels are drawn. */
  public double getBackgroundBlurRadius() { return backgroundBlurRadius; }
  /** Returns the opacity of the music visualizer behind the title screen, 0 through 1. 0 hides it. */
  public double getBackgroundVisualizerOpacity() { return backgroundVisualizerOpacity; }
  /** Returns whether the menus after the title screen have the paper look. It is also true for white menus. */
  public boolean usesPaperMenus() { return paperMenus; }
  /** Returns whether the menus after the title screen are the white variant of the paper look. */
  public boolean usesWhiteSubmenus() { return whiteSubmenus; }
  /**
   * Returns whether the title screen shows the drawn sky of the glass style instead of a picture. A picture
   * that the project chose itself always wins.
   *
   * @param screenAsset background of the menu screen, or {@code null}
   */
  boolean useAeroBackdrop(String screenAsset) {
    return aeroBackdrop && (backgroundImagePath == null || TUTORIAL_TITLE_ART.equals(backgroundImagePath))
        && (screenAsset == null || screenAsset.isBlank() || TUTORIAL_TITLE_ART.equals(screenAsset)
            || legacyTutorialBackground && LEGACY_TUTORIAL_BACKGROUND.equals(screenAsset));
  }

  /**
   * Returns the theme picture for custom framing or opacity. A screen with a picture of its own
   * keeps its own background.
   *
   * @param screenAsset background of the menu screen, or {@code null}
   */
  String titleBackdropImage(String screenAsset) {
    if (legacyTutorialBackground && LEGACY_TUTORIAL_BACKGROUND.equals(screenAsset)) return backgroundImagePath;
    if (!woodlandTitle && backgroundBlurRadius == 0 && backgroundImageOpacity >= 1.0) return null;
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
  /** Both generations of the tutorial share the gameplay and submenu transitions. */
  public boolean isTutorialMenu() { return tutorialDock || woodlandTitle; }
  /** A right-aligned title and a vertical list with a leaf cursor. */
  public boolean isWoodlandTitle() { return woodlandTitle; }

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

  /**
   * Returns the icon of an item in the tutorial's dock. An icon that the project changed is used as it is. The
   * tutorial's own icon is replaced by the drawn version in the glass style.
   *
   * @param id id of the menu item, not {@code null}
   * @param configured icon that the project sets for the item, or {@code null}
   */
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
  /** Total duration of the title-to-story fade, zero when the effect or menu motion is disabled. */
  public int getStoryEntryFadeMs() { return menuMotion ? storyEntryFadeMs : 0; }
  /** Returns the id of the effect on the title image, or {@code null} for none. */
  public String getTitleImageEffect() { return titleImageEffect; }
  /** Returns the path of the title screen's logo, or {@code null} for none. */
  public String getLogoImagePath() { return logoImagePath; }
  /** Returns the optional sounds for navigating this theme. */
  public MenuSounds getSounds() { return sounds; }
  /** Returns the path of the title music, or {@code null} for none. */
  public String getBgmPath() { return bgmPath; }
  /** Time to bring in the title track, independent of visual motion preferences. */
  public int getBgmFadeInMs() { return bgmFadeInMs; }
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
