package com.jvn.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** The options that the editor and the launcher pass to the game player. */
@SuppressWarnings("NullAway")
class RuntimeLaunchArgumentsTest {
  @Test
  void passesTheManifestSettingsInOrder() {
    Properties manifest = new Properties();
    manifest.setProperty("name", " My Game ");
    manifest.setProperty("width", "1280");
    manifest.setProperty("height", "720");
    manifest.setProperty("runtime.ui", "fx");
    manifest.setProperty("runtime.audio", "auto");
    manifest.setProperty("runtime.locale", "de");
    File root = new File("game");

    assertEquals(
        List.of("--assets", root.getAbsolutePath(), "--script", "main.vns", "--play-from=start", "--title", "My Game",
            "--width", "1280", "--height", "720", "--ui", "fx", "--audio", "auto", "--locale", "de", "--perf-hud"),
        RuntimeLaunchArguments.of(root, manifest, "main.vns", "start", true));
  }

  @Test
  void leavesOutMissingSettings() {
    File root = new File("game");
    assertEquals(List.of("--assets", root.getAbsolutePath()),
        RuntimeLaunchArguments.of(root, new Properties(), null, null, false));
  }
}
