package com.jvn.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.input.InputCode;
import java.awt.event.KeyEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SwingLauncherKeyTest {
  /** Prints the codes of some keys, to be run by a JVM with another language. */
  public static final class PrintKeys {
    public static void main(String[] args) {
      for (int key : new int[] {KeyEvent.VK_SPACE, KeyEvent.VK_LEFT, KeyEvent.VK_ENTER, KeyEvent.VK_A}) {
        System.out.print(SwingLauncher.inputCode(key).encode() + " ");
      }
    }
  }

  @Test
  void keysHaveTheSameNamesOnComputersInOtherLanguages() throws Exception {
    Process process = new ProcessBuilder(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-Djava.awt.headless=true", "-Duser.language=es", "-cp", System.getProperty("java.class.path"),
        PrintKeys.class.getName()).start();
    String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

    assertEquals(0, process.waitFor());
    assertEquals(String.join(" ", InputCode.key("SPACE").encode(), InputCode.key("LEFT").encode(),
        InputCode.key("ENTER").encode(), InputCode.key("A").encode()), output.trim());
  }

  @ParameterizedTest
  @CsvSource({
      KeyEvent.VK_ESCAPE + ",ESC", KeyEvent.VK_CONTROL + ",CTRL", KeyEvent.VK_BACK_SPACE + ",BACKSPACE",
      KeyEvent.VK_PAGE_UP + ",Page Up", KeyEvent.VK_NUMPAD0 + ",Numpad 0", KeyEvent.VK_KP_LEFT + ",Left",
      KeyEvent.VK_PRINTSCREEN + ",Print Screen", KeyEvent.VK_F5 + ",F5", KeyEvent.VK_7 + ",7"})
  void keysHaveTheNamesThatJavaFxUses(int key, String name) {
    assertEquals(InputCode.key(name), SwingLauncher.inputCode(key));
  }
}
