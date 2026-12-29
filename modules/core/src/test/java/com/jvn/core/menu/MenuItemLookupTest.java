package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Moving through the enabled items of a menu, and the labels made from item ids. */
class MenuItemLookupTest {
  @Test
  void movesToTheNextEnabledItem() {
    assertEquals(3, MenuItemLookup.nextSelectableIndex(4, 0, 1, false, i -> i == 0 || i == 3));
    assertEquals(0, MenuItemLookup.nextSelectableIndex(4, 3, -1, false, i -> i == 0 || i == 3));
  }

  @Test
  void continuesAtTheOtherEndOnlyWhenWrapping() {
    assertEquals(0, MenuItemLookup.nextSelectableIndex(3, 2, 1, true, i -> true));
    assertEquals(2, MenuItemLookup.nextSelectableIndex(3, 0, -1, true, i -> true));
    assertEquals(2, MenuItemLookup.nextSelectableIndex(3, 2, 1, false, i -> true));
    assertEquals(0, MenuItemLookup.nextSelectableIndex(3, 0, -1, false, i -> true));
  }

  @Test
  void staysWhereItIsWithoutAnotherEnabledItem() {
    assertEquals(1, MenuItemLookup.nextSelectableIndex(3, 1, 1, true, i -> false));
    assertEquals(0, MenuItemLookup.nextSelectableIndex(0, 5, 1, true, i -> true));
  }

  @Test
  void makesLabelsFromIds() {
    assertEquals("Load Game", MenuSceneText.titleize(" load_game "));
    assertEquals("Item", MenuSceneText.titleize(null));
  }
}
