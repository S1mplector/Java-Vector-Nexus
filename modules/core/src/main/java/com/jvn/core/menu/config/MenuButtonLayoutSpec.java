package com.jvn.core.menu.config;

import com.jvn.core.text.TextValues;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the buttons of a menu are, for menus whose buttons were placed one by one instead of in a list.
 * {@link MenuButtonLayoutLoader} reads and writes it.
 *
 * <p>The file is a properties file:
 * <pre>
 * # Button layout header
 * menuId=main
 * resolution=1920x1080
 * menuType=main
 * # Button definitions
 * button.ids=new_game,load
 * button.new_game.label=New Game
 * button.new_game.boundsX=0.25
 * button.new_game.boundsY=0.30
 * button.new_game.boundsW=0.50
 * button.new_game.boundsH=0.08
 * button.new_game.tag=primary
 * button.new_game.asset=assets/ui/btn_main.png
 * button.new_game.hoverAsset=assets/ui/btn_main_hover.png
 * button.new_game.disabledAsset=assets/ui/btn_main_disabled.png
 * </pre>
 *
 * @param menuId menu that the layout is for; {@code default} if it is missing
 * @param resolution screen size that it was made for, such as {@code 1920x1080}; {@code default} if it is
 *     missing
 * @param menuType kind of the menu, or {@code null}
 * @param buttons the buttons in their order
 * @param extras other properties from the file, unmodifiable
 */
public record MenuButtonLayoutSpec(
    String menuId,
    String resolution,
    String menuType,
    List<ButtonBounds> buttons,
    Map<String, String> extras
) {
  public MenuButtonLayoutSpec {
    menuId = TextValues.trimOr(menuId, "default");
    resolution = TextValues.trimOr(resolution, "default");
    menuType = TextValues.trimOr(menuType, null);
    buttons = buttons == null ? List.of() : List.copyOf(buttons);
    extras = extras == null ? Collections.emptyMap()
        : Collections.unmodifiableMap(new LinkedHashMap<>(extras));
  }

  /**
   * The position and pictures of one button. Bounds up to 1 are fractions of the viewport, and larger ones are
   * pixels.
   *
   * @param id identifier, unique within the layout
   * @param label text shown, or {@code null}
   * @param tag free text for telling kinds of buttons apart, or {@code null}
   * @param boundsX left edge, or {@code null}
   * @param boundsY top edge, or {@code null}
   * @param boundsW width, or {@code null}
   * @param boundsH height, or {@code null}
   * @param assetPath image, or {@code null}
   * @param hoverAssetPath image while the mouse is over it, or {@code null}
   * @param disabledAssetPath image while it can't be pressed, or {@code null}
   * @param extras other properties of the button, unmodifiable
   */
  public record ButtonBounds(
      String id,
      String label,
      String tag,
      Double boundsX,
      Double boundsY,
      Double boundsW,
      Double boundsH,
      String assetPath,
      String hoverAssetPath,
      String disabledAssetPath,
      Map<String, String> extras
  ) {
    public ButtonBounds {
      id = TextValues.trimOr(id, "button");
      label = TextValues.trimOr(label, null);
      tag = TextValues.trimOr(tag, null);
      if (boundsX != null && !Double.isFinite(boundsX)) boundsX = null;
      if (boundsY != null && !Double.isFinite(boundsY)) boundsY = null;
      if (boundsW != null && !Double.isFinite(boundsW)) boundsW = null;
      if (boundsH != null && !Double.isFinite(boundsH)) boundsH = null;
      assetPath = TextValues.trimOr(assetPath, null);
      hoverAssetPath = TextValues.trimOr(hoverAssetPath, null);
      disabledAssetPath = TextValues.trimOr(disabledAssetPath, null);
      extras = extras == null ? Collections.emptyMap()
          : Collections.unmodifiableMap(new LinkedHashMap<>(extras));
    }

    /** Returns whether all four bounds are set. If not, the menu's layout places the button. */
    public boolean hasBounds() {
      return boundsX != null && boundsY != null && boundsW != null && boundsH != null;
    }

  }

  /**
   * Creates a layout without buttons.
   *
   * @param menuType kind of the menu, or {@code null}
   */
  public static MenuButtonLayoutSpec empty(String menuId, String resolution, String menuType) {
    return new MenuButtonLayoutSpec(menuId, resolution, menuType, List.of(), Map.of());
  }
}
