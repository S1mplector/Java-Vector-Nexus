package com.jvn.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Guards the build setting that keeps tests away from the settings and saves of the person running them. */
class TestHomeIsolationTest {
  @Test
  void testsDoNotUseTheRealHomeFolder() throws Exception {
    Path testHome = Path.of(System.getProperty("user.home"));
    assertTrue(Files.isDirectory(testHome), "The test home should exist: " + testHome);
    for (String variable : new String[] {"HOME", "USERPROFILE"}) {
      String realHome = System.getenv(variable);
      if (realHome == null || realHome.isBlank() || !Files.isDirectory(Path.of(realHome))) continue;
      assertFalse(Files.isSameFile(testHome, Path.of(realHome)),
          "Tests are using the real home folder. Run them through Gradle, which replaces user.home.");
    }
  }
}
