package com.jvn.core.vn;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.jvn.core.io.PropertiesFiles;

/**
 * Loads and saves a player's {@link VnSettings} as a properties file. A problem with one value doesn't affect
 * the others, and a problem with the file never keeps the game from starting.
 */
public class VnSettingsStore {
  private static final Logger log = LoggerFactory.getLogger(VnSettingsStore.class);
  private final Path settingsPath;

  /** Creates a store for the settings file of the current game. */
  public VnSettingsStore() {
    this(VnStoragePaths.settings().toString());
  }

  /**
   * Creates a store for a settings file, which doesn't have to exist yet.
   *
   * @param path path of the file
   */
  public VnSettingsStore(String path) {
    this.settingsPath = Paths.get(path);
  }

  /**
   * Loads the settings. Values that are missing or can't be read keep their defaults, and values out of range
   * are limited. If the file can't be read at all, a copy of it is kept, because the next save replaces it.
   *
   * @return the settings, never {@code null}
   */
  public VnSettings load() {
    VnSettings s = new VnSettings();
    try {
      ensureDir();
      if (Files.exists(settingsPath)) {
        Properties p = PropertiesFiles.load(settingsPath);
        read(p, "text_speed", value -> s.setTextSpeed(Integer.parseInt(value)));
        read(p, "bgm_volume", value -> s.setBgmVolume(Float.parseFloat(value)));
        read(p, "sfx_volume", value -> s.setSfxVolume(Float.parseFloat(value)));
        read(p, "voice_volume", value -> s.setVoiceVolume(Float.parseFloat(value)));
        read(p, "auto_play_delay", value -> s.setAutoPlayDelay(Long.parseLong(value)));
        read(p, "skip_unread_text", value -> s.setSkipUnreadText(Boolean.parseBoolean(value)));
        read(p, "skip_after_choices", value -> s.setSkipAfterChoices(Boolean.parseBoolean(value)));
        read(p, "click_reveal_before_advance", value -> s.setClickRevealBeforeAdvance(Boolean.parseBoolean(value)));
        read(p, "physics_fixed_step_ms", value -> s.setPhysicsFixedStepMs(Long.parseLong(value)));
        read(p, "physics_max_substeps", value -> s.setPhysicsMaxSubSteps(Integer.parseInt(value)));
        read(p, "physics_default_friction", value -> s.setPhysicsDefaultFriction(Double.parseDouble(value)));
        read(p, "input_profile_path", value -> s.setInputProfilePath(value));
        read(p, "input_profile_serialized", value -> s.setInputProfileSerialized(value));
        read(p, "display_width", value -> s.setDisplayWidth(Integer.parseInt(value)));
        read(p, "display_height", value -> s.setDisplayHeight(Integer.parseInt(value)));
        read(p, "auto_fit_resolution", value -> s.setAutoFitResolution(Boolean.parseBoolean(value)));
        read(p, "accessibility_theme", value -> s.setAccessibilityTheme(value));
        read(p, "text_to_speech_enabled", value -> s.setTextToSpeechEnabled(Boolean.parseBoolean(value)));
        read(p, "ui_font_scale", value -> s.setUiFontScale(Double.parseDouble(value)));
      }
    } catch (Exception e) {
      log.warn("Could not read settings from {}; using defaults: {}", settingsPath, e.toString());
      // The next save replaces this file.
      if (Files.exists(settingsPath)) PropertiesFiles.keepUnreadableCopy(settingsPath);
    }
    return s;
  }

  /** Saves all settings, creating the folder if necessary. A failure is only logged. {@code null} is ignored. */
  public void save(VnSettings s) {
    if (s == null) return;
    try {
      ensureDir();
      Properties p = new Properties();
      p.setProperty("text_speed", Integer.toString(s.getTextSpeed()));
      p.setProperty("bgm_volume", Float.toString(s.getBgmVolume()));
      p.setProperty("sfx_volume", Float.toString(s.getSfxVolume()));
      p.setProperty("voice_volume", Float.toString(s.getVoiceVolume()));
      p.setProperty("auto_play_delay", Long.toString(s.getAutoPlayDelay()));
      p.setProperty("skip_unread_text", Boolean.toString(s.isSkipUnreadText()));
      p.setProperty("skip_after_choices", Boolean.toString(s.isSkipAfterChoices()));
      p.setProperty("click_reveal_before_advance", Boolean.toString(s.isClickRevealBeforeAdvance()));
      p.setProperty("physics_fixed_step_ms", Long.toString(s.getPhysicsFixedStepMs()));
      p.setProperty("physics_max_substeps", Integer.toString(s.getPhysicsMaxSubSteps()));
      p.setProperty("physics_default_friction", Double.toString(s.getPhysicsDefaultFriction()));
      p.setProperty("input_profile_path", s.getInputProfilePath());
      p.setProperty("input_profile_serialized", s.getInputProfileSerialized());
      p.setProperty("display_width", Integer.toString(s.getDisplayWidth()));
      p.setProperty("display_height", Integer.toString(s.getDisplayHeight()));
      p.setProperty("auto_fit_resolution", Boolean.toString(s.isAutoFitResolution()));
      p.setProperty("accessibility_theme", s.getAccessibilityTheme());
      p.setProperty("text_to_speech_enabled", Boolean.toString(s.isTextToSpeechEnabled()));
      p.setProperty("ui_font_scale", Double.toString(s.getUiFontScale()));
      PropertiesFiles.store(settingsPath, p, "JVN Settings");
    } catch (Exception e) {
      log.warn("Could not save settings to {}: {}", settingsPath, e.toString());
    }
  }

  /** Applies one saved value. Missing and malformed values keep the default. */
  private void read(Properties properties, String key, Consumer<String> setter) {
    String value = properties.getProperty(key);
    if (value == null) return;
    try {
      setter.accept(value);
    } catch (RuntimeException e) {
      log.warn("Ignoring invalid setting {}={} in {}", key, value, settingsPath);
    }
  }

  /** Creates the folder of the settings file if it is missing. */
  private void ensureDir() throws Exception {
    Path dir = settingsPath.getParent();
    if (dir != null) Files.createDirectories(dir);
  }
}
