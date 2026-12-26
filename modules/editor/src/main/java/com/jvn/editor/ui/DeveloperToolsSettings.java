package com.jvn.editor.ui;

import com.jvn.core.io.PropertiesFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The options of the DevTools menu on disk. The editor and the launcher share the file, so it is read every time. */
final class DeveloperToolsSettings {
  private static final Logger log = LoggerFactory.getLogger(DeveloperToolsSettings.class);

  private final Path file;

  DeveloperToolsSettings(Path file) {
    this.file = file;
  }

  /** Returns an option, or the fallback if it isn't set or the file can't be read. */
  String get(String key, String fallback) {
    try {
      return read().getProperty(key, fallback);
    } catch (IOException e) {
      log.warn("The DevTools settings in {} could not be read; using the default for {}", file, key, e);
      return fallback;
    }
  }

  /**
   * Changes one option and keeps the others. If the file can't be read, a copy of it is kept and a new file is
   * started.
   *
   * @param value the new value, or {@code null} to remove the option
   * @throws IOException if the option was not saved, also because an unreadable file could not be copied
   */
  void set(String key, String value) throws IOException {
    Properties properties;
    try {
      properties = read();
    } catch (IOException e) {
      if (!PropertiesFiles.keepUnreadableCopy(file)) throw e;
      properties = new Properties();
    }
    if (value == null) properties.remove(key);
    else properties.setProperty(key, value);
    ensureExists();
    EditorFiles.storeProperties(file, properties, "JVN Developer Tools");
  }

  /** Creates an empty file if there is none, so that it can be shown to the user. */
  void ensureExists() throws IOException {
    Path parent = file.getParent();
    if (parent != null) Files.createDirectories(parent);
    if (!Files.exists(file)) Files.writeString(file, "# JVN Developer Tools\n");
  }

  private Properties read() throws IOException {
    return Files.isRegularFile(file) ? PropertiesFiles.load(file) : new Properties();
  }
}
