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

/** Runs the real {@code jvn.bat} with a stand-in for Gradle that writes down how it was started. */
@EnabledOnOs(OS.WINDOWS)
class WindowsHubStartTest {
  private static final Path PROJECT = Path.of("..", "..").toAbsolutePath().normalize();

  /** {@code cmd /K} keeps its window open after the command ends. */
  @Test
  void restartingTheHubLeavesNoTerminalWindowOpen(@TempDir Path folder) throws Exception {
    Path root = Files.createDirectories(folder.resolve("My Engine"));
    Files.copy(PROJECT.resolve("jvn.bat"), root.resolve("jvn.bat"));
    Path script = Path.of("scripts", "start-hub.ps1");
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
    waitUntilUnused(root);
  }

  /** Waits for the hidden process to end. Windows refuses to rename or delete a folder that a process runs in. */
  private static void waitUntilUnused(Path root) throws InterruptedException {
    for (int i = 0; i < 300; i++) {
      try {
        Files.move(root, root.resolveSibling("unused"));
        return;
      } catch (IOException stillUsed) {
        Thread.sleep(100);
      }
    }
  }
}
