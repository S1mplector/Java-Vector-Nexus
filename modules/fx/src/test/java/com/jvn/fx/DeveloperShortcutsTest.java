package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

class DeveloperShortcutsTest {
  private final List<String> actions = new ArrayList<>();

  @Test void keysWorkWhileAGameIsBeingMade() {
    DeveloperShortcuts shortcuts = shortcuts(true);
    assertTrue(shortcuts.handle(KeyCode.R, true));
    assertTrue(shortcuts.handle(KeyCode.F10, false));
    assertEquals(List.of("reload", "Example2DScene"), actions);
  }

  @Test void keysOfAPackagedGameBelongToTheGame() {
    DeveloperShortcuts shortcuts = shortcuts(false);
    assertFalse(shortcuts.handle(KeyCode.R, true));
    assertFalse(shortcuts.handle(KeyCode.F10, false));
    assertEquals(List.of(), actions);
  }

  @Test void otherKeysAreLeftAlone() {
    DeveloperShortcuts shortcuts = shortcuts(true);
    assertFalse(shortcuts.handle(KeyCode.R, false), "R alone renames a save");
    assertFalse(shortcuts.handle(KeyCode.F3, false));
    assertFalse(shortcuts.handle(KeyCode.F11, false));
    assertEquals(List.of(), actions);
  }

  private DeveloperShortcuts shortcuts(boolean enabled) {
    return new DeveloperShortcuts(enabled, () -> actions.add("reload"),
        scene -> actions.add(scene.getClass().getSimpleName()));
  }
}
