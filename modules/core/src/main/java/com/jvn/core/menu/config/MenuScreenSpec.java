package com.jvn.core.menu.config;

import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * One menu. The texts may be {@code i18n:} keys.
 *
 * @param id name by which actions refer to this menu
 * @param titleText title, or {@code null} for the default
 * @param subtitleText subtitle, or {@code null} for none
 * @param hintsText key hints at the bottom, or {@code null} for the default
 * @param layoutId layout in the {@link MenuProfile}
 * @param defaultStyleId style for items that don't name one
 * @param wrapSelection whether moving past the last item selects the first
 * @param items the entries, in order
 * @param backgroundAsset background image, or {@code null} to use the style's
 */
public record MenuScreenSpec(
    String id,
    String titleText,
    String subtitleText,
    String hintsText,
    String layoutId,
    String defaultStyleId,
    boolean wrapSelection,
    List<MenuItemSpec> items,
    String backgroundAsset
) {
  /** Creates a menu without a subtitle. */
  public MenuScreenSpec(String id, String titleText, String hintsText,
                        String layoutId, String defaultStyleId,
                        boolean wrapSelection, List<MenuItemSpec> items) {
    this(id, titleText, null, hintsText, layoutId, defaultStyleId, wrapSelection, items, null);
  }

  /** Creates a menu with a subtitle. */
  public MenuScreenSpec(String id, String titleText, String subtitleText, String hintsText,
                        String layoutId, String defaultStyleId,
                        boolean wrapSelection, List<MenuItemSpec> items) {
    this(id, titleText, subtitleText, hintsText, layoutId, defaultStyleId, wrapSelection, items, null);
  }

  /** Trims the texts. Missing ids become {@code main} for the menu and {@code default} for layout and style. */
  public MenuScreenSpec {
    id = TextValues.trimOr(id, "main");
    titleText = normalizeText(titleText, null);
    subtitleText = normalizeText(subtitleText, null);
    hintsText = normalizeText(hintsText, null);
    layoutId = TextValues.trimOr(layoutId, "default");
    defaultStyleId = TextValues.trimOr(defaultStyleId, "default");
    items = items == null ? List.of() : List.copyOf(items);
    backgroundAsset = TextValues.trimOr(backgroundAsset, null);
  }

  /** Trims a text but keeps an empty one, which means that nothing is shown. {@code null} gives the default. */
  private static String normalizeText(String v, String def) {
    if (v == null) return def;
    String t = v.trim();
    return t.isEmpty() ? "" : t;
  }
}
