package com.jvn.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GradlePropertiesTest {
  @TempDir Path root;

  @Test
  void readsTrimmedValuesAndToleratesProblems() throws Exception {
    assertNull(GradleProperties.read(null, "javaVersion"));
    assertNull(GradleProperties.read(root, "javaVersion"));
    assertEquals(-1, GradleProperties.javaVersion(root));

    Path file = root.resolve("gradle.properties");
    Files.writeString(file, "# comment\njavaVersion = 21 \norg.gradle.parallel=true\n");
    assertEquals("21", GradleProperties.read(root, "javaVersion"));
    assertEquals(21, GradleProperties.javaVersion(root));
    assertNull(GradleProperties.read(root, "missing"));

    Files.writeString(file, "javaVersion=latest\n");
    assertEquals(-1, GradleProperties.javaVersion(root));
    Files.writeString(file, "javaVersion=21\njvnBuildDir=C:\\users\\me\n");
    assertNull(GradleProperties.read(root, "javaVersion"));
  }
}
