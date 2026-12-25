package com.jvn.core.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PropertiesFilesTest {
  @TempDir Path dir;

  @Test
  void storesAndLoadsValues() throws IOException {
    Properties properties = new Properties();
    properties.setProperty("name", "caf\u00e9");
    Path file = dir.resolve("new/folder/a.properties");
    PropertiesFiles.store(file, properties, "Test");
    assertEquals(properties, PropertiesFiles.load(file));
  }

  @Test
  void malformedTextIsAnErrorInsteadOfPartOfTheFile() throws IOException {
    Path file = Files.writeString(dir.resolve("a.properties"), "first=1\npath=C:\\users\nlast=2\n");
    assertThrows(IOException.class, () -> PropertiesFiles.load(file));
  }

  @Test
  void keepsOneCopyOfEachUnreadableVersion() throws IOException {
    Path file = Files.writeString(dir.resolve("a.properties"), "one");
    assertTrue(PropertiesFiles.keepUnreadableCopy(file));
    assertTrue(PropertiesFiles.keepUnreadableCopy(file));
    Files.writeString(file, "two");
    assertTrue(PropertiesFiles.keepUnreadableCopy(file));
    assertEquals("one", Files.readString(dir.resolve("a.properties.corrupt")));
    assertEquals("two", Files.readString(dir.resolve("a.properties.corrupt-2")));
    assertFalse(Files.exists(dir.resolve("a.properties.corrupt-3")));
    assertFalse(PropertiesFiles.keepUnreadableCopy(dir.resolve("missing")));
  }
}
