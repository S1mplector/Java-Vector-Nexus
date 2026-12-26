package com.jvn.core.menu;

import static com.jvn.core.menu.MenuSceneText.resolveDisplayText;

import com.jvn.core.engine.Engine;
import com.jvn.core.localization.Localization;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuLayoutSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuProfileLoader;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.VnHistory;
import com.jvn.core.vn.VnScene;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * The screen that shows the dialogue so far. It reads the history and scroll position of the running story
 * and stays empty without one.
 */
public class HistoryMenuScene implements Scene {
  private static final Logger LOG = LoggerFactory.getLogger(HistoryMenuScene.class);

  private final Engine engine;
  private final VnScene vnScene;
  private final MenuProfile menuProfile;
  private final MenuScreenSpec menuScreen;
  private final MenuLayoutSpec menuLayout;

  /**
   * Creates the screen with the game's own menus.
   *
   * @param engine used to close the screen; may be {@code null}
   * @param vnScene the running story; may be {@code null}
   */
  public HistoryMenuScene(Engine engine, VnScene vnScene) {
    this(engine, vnScene, null);
  }

  /**
   * Creates the screen.
   *
   * @param engine used to close the screen; may be {@code null}
   * @param vnScene the running story; may be {@code null}
   * @param profile the game's menus; {@code null} loads them from the assets
   */
  public HistoryMenuScene(Engine engine, VnScene vnScene, MenuProfile profile) {
    this.engine = engine;
    this.vnScene = vnScene;
    if (profile == null) {
      MenuProfileLoader.LoadResult menuLoad = MenuProfileLoader.loadWithDiagnostics();
      this.menuProfile = menuLoad.profile();
      for (String warning : menuLoad.diagnostics()) {
        LOG.warn("Menu profile: {}", warning);
      }
    } else {
      this.menuProfile = profile;
    }
    this.menuScreen = menuProfile.screen("history");
    this.menuLayout = menuProfile.layout(menuScreen.layoutId());
  }

  /** Returns the running story, or {@code null} if there is none. */
  public VnScene getVnScene() {
    return vnScene;
  }

  /** Returns the layout of the menu. */
  public MenuLayoutSpec getMenuLayout() {
    return menuLayout;
  }

  /** Returns the menu as it is configured. */
  public MenuScreenSpec getMenuScreen() {
    return menuScreen;
  }

  /** Returns the default style of the menu's items. */
  public MenuStyleSpec getDefaultMenuStyle() {
    return menuProfile.style(menuScreen.defaultStyleId());
  }

  /** Returns the style of the menu's {@code history_entry} item, or the menu's default style. */
  public MenuStyleSpec getEntryStyle() {
    for (MenuItemSpec item : menuScreen.items()) {
      if (item != null && "history_entry".equalsIgnoreCase(item.id())) {
        String styleId = item.styleId() == null || item.styleId().isBlank()
            ? menuScreen.defaultStyleId()
            : item.styleId();
        return menuProfile.style(styleId);
      }
    }
    return getDefaultMenuStyle();
  }

  /** Returns the title in the player's language. */
  public String getDisplayTitle() {
    String title = resolveDisplayText(menuScreen.titleText());
    return title != null ? title : Localization.t("history.title");
  }

  /** Returns the subtitle in the player's language, or {@code null} if there is none. */
  public String getDisplaySubtitle() {
    return resolveDisplayText(menuScreen.subtitleText());
  }

  /** Returns the key hints in the player's language. */
  public String getDisplayHints() {
    String hints = resolveDisplayText(menuScreen.hintsText());
    return hints != null ? hints : Localization.t("history.hint");
  }

  /** Returns the story's dialogue history; empty without a story. */
  public List<VnHistory.HistoryEntry> getEntries() {
    if (vnScene == null || vnScene.getState() == null || vnScene.getState().getHistory() == null) {
      return List.of();
    }
    return vnScene.getState().getHistory().getEntries();
  }

  /** Returns how many lines the history is scrolled. */
  public int getScrollOffset() {
    if (vnScene == null || vnScene.getState() == null) return 0;
    return vnScene.getState().getHistoryScroll();
  }

  /** Goes back to the newest lines. */
  public void clearScroll() {
    if (vnScene == null || vnScene.getState() == null) return;
    vnScene.getState().clearHistoryScroll();
  }

  /**
   * Scrolls the history.
   *
   * @param delta lines to scroll, positive towards older ones
   */
  public void scrollByLines(int delta) {
    if (vnScene == null || vnScene.getState() == null) return;
    vnScene.getState().scrollHistoryByLines(delta);
  }

  /** Leaves the screen. */
  public void close() {
    if (engine != null) {
      engine.scenes().pop();
    }
  }

  /**
   * Returns how many lines fit on the screen, at least 1. A limit in the menu's layout takes precedence.
   *
   * @param height height of the screen in pixels
   */
  public int linesPerPage(double height) {
    double top = resolveCoordinate(menuLayout.listYStart(), height);
    double titleY = menuLayout.titleY() != null ? resolveCoordinate(menuLayout.titleY(), height) : 0.0;
    double lineHeight = menuLayout.lineHeight() > 0 ? menuLayout.lineHeight() : 34.0;
    double contentTop = Math.max(top, titleY + lineHeight * 1.4);
    double contentBottom = Math.max(contentTop + lineHeight, height - Math.max(0.0, menuLayout.hintsBottomMargin()) - 26.0);
    double available = Math.max(lineHeight, contentBottom - contentTop);
    if (menuLayout.maxVisibleItems() != null) {
      return Math.max(1, menuLayout.maxVisibleItems());
    }
    return Math.max(1, (int) Math.floor(available / lineHeight));
  }

  @Override
  public void update(long deltaMs) {
  }

  private static double resolveCoordinate(double value, double total) {
    return value <= 1.0 ? total * value : value;
  }
}
