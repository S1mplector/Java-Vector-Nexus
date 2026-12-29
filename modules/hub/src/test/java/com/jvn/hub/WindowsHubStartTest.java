package com.jvn.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Runs the real {@code jvn.bat} and shortcuts with a stand-in for Gradle that writes down how it was started. */
@EnabledOnOs(OS.WINDOWS)
class WindowsHubStartTest {
  private static final Path PROJECT = Path.of("..", "..").toAbsolutePath().normalize();

  /** {@code cmd /K} keeps its window open after the command ends. */
  @Test
  void restartingTheHubLeavesNoTerminalWindowOpen(@TempDir Path folder) throws Exception {
    Path root = Files.createDirectories(folder.resolve("My Engine"));
    Files.copy(PROJECT.resolve("jvn.bat"), root.resolve("jvn.bat"));
    Path script = Path.of("scripts", "start-app.ps1");
    if (Files.exists(PROJECT.resolve(script))) {
      Files.createDirectories(root.resolve("scripts"));
      Files.copy(PROJECT.resolve(script), root.resolve(script));
    }
    Files.write(root.resolve("gradlew.bat"), List.of(
        "@echo off",
        "setlocal EnableDelayedExpansion",
        "echo output of the build",
        "(echo(!CMDCMDLINE!",
        "echo(%*",
        "echo(!JVN_HUB_RELAUNCH_READY_FILE!)>\"%~dp0started.tmp\"",
        "ren \"%~dp0started.tmp\" started.txt",
        "exit 0"), Charset.defaultCharset());

    var builder = new ProcessBuilder(JvnHub.hubRelaunchCommand(root, "Windows 11")).directory(root.toFile())
        .redirectErrorStream(true).redirectOutput(folder.resolve("output.txt").toFile());
    builder.environment().put("JVN_HUB_RELAUNCH_READY_FILE", "ready file");
    builder.environment().put("LOCALAPPDATA", folder.resolve("local").toString());
    Process process = builder.start();
    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "The command must not wait for the Hub to close");
    assertEquals(0, process.exitValue(), Files.readString(folder.resolve("output.txt"), Charset.defaultCharset()));

    Path started = root.resolve("started.txt");
    for (int i = 0; i < 300 && !Files.exists(started); i++) Thread.sleep(100);
    var lines = Files.readAllLines(started, Charset.defaultCharset());
    assertFalse(lines.get(0).toLowerCase(Locale.ROOT).contains("/k"), lines.get(0));
    assertTrue(lines.get(1).contains(":hub:run"), lines.get(1));
    assertEquals("ready file", lines.get(2).trim(), "The new Hub reports to the old one through this file");
    assertTrue(becomesUnused(root), "The hidden process must end with the Hub");
  }

  /** The shortcuts used to stop with a message as soon as the build printed a warning. */
  @ParameterizedTest
  @CsvSource({"'', :hub:run", "/editor, :editor:run"})
  void shortcutsStartDespiteWarningsOfTheBuild(String argument, String task, @TempDir Path folder) throws Exception {
    Path root = Files.createDirectories(folder.resolve("My Engine"));
    for (String file : List.of("jvn.bat", "install-windows-launcher.ps1", "scripts/start-app.ps1",
        "modules/hub/src/main/resources/com/jvn/hub/images/jvn_hub_icon.ico",
        "modules/editor/src/main/resources/com/jvn/editor/images/jvn_editor_icon.ico")) {
      if (!Files.exists(PROJECT.resolve(file))) continue;
      Files.createDirectories(root.resolve(file).getParent());
      Files.copy(PROJECT.resolve(file), root.resolve(file));
    }
    Files.write(root.resolve("gradlew.bat"), List.of(
        "@echo off",
        "echo a warning 1>&2",
        "ping -n 2 127.0.0.1 >nul",
        "(echo %*)>\"%~dp0started.tmp\"",
        "ren \"%~dp0started.tmp\" started.txt"), Charset.defaultCharset());
    Path shortcuts = folder.resolve("shortcuts");
    run(folder, "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
        root.resolve("install-windows-launcher.ps1").toString(), "-ShortcutDir", shortcuts.toString());
    assertTrue(Files.exists(shortcuts.resolve("JVN Engine Hub.lnk")));
    assertTrue(Files.exists(shortcuts.resolve("JVN Editor.lnk")));

    Path local = folder.resolve("local").resolve("JVN Engine Hub");
    run(folder, "wscript.exe", local.resolve("jvn-engine-hub-launcher.vbs").toString(), argument);
    Path file = root.resolve("started.txt");
    for (int i = 0; i < 150 && !Files.exists(file); i++) Thread.sleep(100);
    assertTrue(Files.exists(file), "The build must go on after a warning");
    String started = Files.readString(file, Charset.defaultCharset());
    assertTrue(becomesUnused(root), "A message about a failed start is still open");
    assertTrue(started.contains(task), started);
    try (var logs = Files.list(local.resolve("Logs"))) {
      Path log = logs.findFirst().orElseThrow();
      assertTrue(Files.readString(log, Charset.defaultCharset()).contains("a warning"), "The log keeps the warning");
    }
  }

  /** Runs a command in the engine folder and with its own folder for logs and installed files. */
  private static void run(Path folder, String... command) throws Exception {
    var builder = new ProcessBuilder(command).directory(folder.resolve("My Engine").toFile())
        .redirectErrorStream(true).redirectOutput(folder.resolve("output.txt").toFile());
    builder.environment().put("LOCALAPPDATA", folder.resolve("local").toString());
    Process process = builder.start();
    assertTrue(process.waitFor(30, TimeUnit.SECONDS));
    assertEquals(0, process.exitValue(), Files.readString(folder.resolve("output.txt"), Charset.defaultCharset()));
  }

  /** Waits for the hidden process to end. Windows refuses to rename or delete a folder that a process runs in. */
  private static boolean becomesUnused(Path root) throws InterruptedException {
    for (int i = 0; i < 150; i++) {
      try {
        Files.move(root, root.resolveSibling("unused"));
        return true;
      } catch (IOException stillUsed) {
        Thread.sleep(100);
      }
    }
    return false;
  }
}
