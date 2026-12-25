package com.jvn.core.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InputCodeTest {
  @Test void javaFxKeyNamesMatchTheNamesScriptsAndBindingsUse() {
    assertEquals(InputCode.key("ESCAPE"), InputCode.key("Esc"));
    assertEquals(InputCode.key("CONTROL"), InputCode.key("Ctrl"));
    assertEquals(InputCode.key("BACK_SPACE"), InputCode.key("Backspace"));
    assertEquals(InputCode.key("ESCAPE"), InputCode.decode("KEYBOARD|0||ESC"));

    var input = new Input();
    input.keyDown(InputCode.key("Esc"));
    assertTrue(input.wasKeyPressed("ESCAPE"));
  }
}
