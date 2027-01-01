package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The engine's English texts must cover every key that its menus and displays ask for. */
class EngineTextsTest {
  private static final Pattern LOOKUP = Pattern.compile("Localization\\.t\\(\"([^\"]+)\"\\)");

  @Test void everyKeyUsedByTheEngineHasAnEnglishText() throws Exception {
    Properties texts = new Properties();
    try (InputStream in = getClass().getClassLoader().getResourceAsStream("game/strings/en.properties")) {
      texts.load(new InputStreamReader(in, StandardCharsets.UTF_8));
    }
    TreeSet<String> missing = new TreeSet<>();
    int lookups = 0;
    for (String module : List.of("core", "fx", "runtime")) {
      try (var files = Files.walk(Path.of("..", module, "src/main/java"))) {
        for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
          Matcher lookup = LOOKUP.matcher(Files.readString(file));
          while (lookup.find()) {
            lookups++;
            if (texts.getProperty(lookup.group(1), "").isBlank()) missing.add(lookup.group(1));
          }
        }
      }
    }
    assertTrue(lookups > 50, "The sources were not found");
    assertEquals(new TreeSet<String>(), missing);
  }
}
