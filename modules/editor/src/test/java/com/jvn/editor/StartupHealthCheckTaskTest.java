package com.jvn.editor;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StartupHealthCheckTaskTest {
  @TempDir Path root;

  @Test
  void readsTheMajorJavaVersionFromOldAndNewFormats() {
    assertEquals(21, StartupHealthCheckTask.parseJavaMajor("21.0.4"));
    assertEquals(8, StartupHealthCheckTask.parseJavaMajor("1.8.0_402"));
    assertEquals(25, StartupHealthCheckTask.parseJavaMajor("25-ea"));
    assertEquals(-1, StartupHealthCheckTask.parseJavaMajor("unknown"));
    assertEquals(-1, StartupHealthCheckTask.parseJavaMajor(null));
  }

  @Test
  void readsTheRequiredJavaVersionFromTheGradleProperties() throws Exception {
    assertEquals(-1, StartupHealthCheckTask.readRequiredJavaVersion(root));
    Files.writeString(root.resolve("gradle.properties"), "javaVersion= 21 \n");
    assertEquals(21, StartupHealthCheckTask.readRequiredJavaVersion(root));
    Files.writeString(root.resolve("gradle.properties"), "javaVersion=latest\n");
    assertEquals(-1, StartupHealthCheckTask.readRequiredJavaVersion(root));
  }

  @Test
  void marksProblemsInTheOutputOfAStartedProcess() {
    assertEquals("ERROR", StartupHealthCheckTask.classifyStartupLine("Build FAILED"));
    assertEquals("WARN", StartupHealthCheckTask.classifyStartupLine("Deprecated feature used"));
    assertEquals("INFO", StartupHealthCheckTask.classifyStartupLine("Gradle 9.1.0"));
    assertEquals("INFO", StartupHealthCheckTask.classifyStartupLine(null));
  }
}
