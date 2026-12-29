package com.jvn.editor;

import com.jvn.core.io.PropertiesFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Reads settings from the {@code gradle.properties} file of a workspace. */
public final class GradleProperties {
  private static final Logger log = LoggerFactory.getLogger(GradleProperties.class);

  private GradleProperties() {}

  /**
   * Returns a value from the {@code gradle.properties} file of a folder. The file is read again on each call.
   *
   * @param root folder of the workspace; may be {@code null}
   * @param key name of the property
   * @return the trimmed value, or {@code null} if the folder is {@code null} or the file or key is missing. A
   *     file that can't be read is logged and gives {@code null} too.
   */
  public static String read(Path root, String key) {
    if (root == null) return null;
    Path file = root.resolve("gradle.properties");
    if (!Files.isRegularFile(file)) return null;
    try {
      String value = PropertiesFiles.load(file).getProperty(key);
      return value == null ? null : value.trim();
    } catch (IOException e) {
      log.warn("Could not read {} from {}: {}", key, file, e.toString());
      return null;
    }
  }

  /**
   * Returns the major Java version with which the workspace is built, from its property {@code javaVersion}, or
   * -1 if it is missing or not a number.
   */
  public static int javaVersion(Path root) {
    String version = read(root, "javaVersion");
    if (version == null) return -1;
    try {
      return Integer.parseInt(version);
    } catch (NumberFormatException e) {
      return -1;
    }
  }
}
