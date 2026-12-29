package com.jvn.core.menu;

import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.menu.config.MenuStyleSpec;
import java.util.function.IntPredicate;

/** Finds items in a menu screen for the menu scenes. */
final class MenuItemLookup {
  private MenuItemLookup() {}

  static MenuItemSpec itemForItemId(MenuScreenSpec screen, String... ids) {
    if (ids == null) return null;
    for (String id : ids) {
      if (id == null || id.isBlank()) continue;
      for (MenuItemSpec item : screen.items()) {
        if (item != null && id.equalsIgnoreCase(item.id())) return item;
      }
    }
    return null;
  }

  static MenuActionSpec actionForItemId(MenuScreenSpec screen, String... ids) {
    MenuItemSpec item = itemForItemId(screen, ids);
    return item == null ? null : item.action();
  }

  /** Returns the first matching item's style, skipping matches that do not set one. */
  static MenuStyleSpec styleForItemId(MenuProfile profile, MenuScreenSpec screen, String... ids) {
    if (ids == null) return null;
    for (String id : ids) {
      if (id == null || id.isBlank()) continue;
      for (MenuItemSpec item : screen.items()) {
        if (item != null
            && id.equalsIgnoreCase(item.id())
            && item.styleId() != null
            && !item.styleId().isBlank()) {
          return profile.style(item.styleId());
        }
      }
    }
    return null;
  }

  /** Returns the enabled index at or after {@code fallback}, wrapping around the list. */
  static int firstSelectableIndex(int count, int fallback, IntPredicate enabled) {
    if (count <= 0) return 0;
    int start = Math.max(0, Math.min(fallback, count - 1));
    if (enabled.test(start)) return start;
    for (int i = 1; i <= count; i++) {
      int idx = (start + i) % count;
      if (enabled.test(idx)) return idx;
    }
    return start;
  }

  /**
   * Returns the next enabled index in a direction, or {@code from} if there is none.
   *
   * @param dir 1 for down and -1 for up
   * @param wrap whether the search continues at the other end of the list
   */
  static int nextSelectableIndex(int count, int from, int dir, boolean wrap, IntPredicate enabled) {
    if (count <= 0) return 0;
    int idx = Math.max(0, Math.min(from, count - 1));
    for (int i = 0; i < count; i++) {
      idx += dir;
      if (wrap) idx = (idx + count) % count;
      if (idx < 0 || idx >= count) return from;
      if (enabled.test(idx)) return idx;
    }
    return from;
  }
}
