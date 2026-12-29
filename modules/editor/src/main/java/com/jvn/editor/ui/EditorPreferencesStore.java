package com.jvn.editor.ui;

import com.jvn.core.io.PropertiesFiles;
import com.jvn.core.text.TextValues;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps the preferences of the editor and launcher in a properties file. */
public final class EditorPreferencesStore {
  private static final Logger log = LoggerFactory.getLogger(EditorPreferencesStore.class);

  static final String KEY_CODE_EDITOR_FONT_SIZE = "codeEditorFontSize";
  static final String KEY_EDITOR_MAX_FPS = "editorMaxFps";
  static final String KEY_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = "vns.largeTimelineBlockActionThreshold";
  static final String KEY_EDITOR_THEME = "editor.theme";
  static final String KEY_SHOW_WELCOME_ON_STARTUP = "showWelcomeOnStartup";
  static final String KEY_LOAD_SIDEBAR_EXTENSIONS_ON_DEMAND = "loadSidebarExtensionsOnDemand";
  static final String KEY_AUTO_SAVE_BEFORE_RUN = "autoSaveBeforeRun";
  static final String KEY_EDITOR_RUNTIME_PERF_HUD = "editor.runtimePerfHud";
  static final String KEY_EDITOR_CONFIRM_RUN_PROJECT = "editor.confirmRunProject";
  static final String KEY_VNS_WORD_WRAP_BY_DEFAULT = "vns.wordWrapByDefault";
  static final String KEY_VNS_MINIMAP_VISIBLE = "vns.minimapVisible";
  static final String KEY_DEFAULT_TEXT_EDITOR = "defaultTextEditor";
  static final String KEY_CUSTOM_TEXT_EDITOR_COMMAND = "customTextEditorCommand";
  static final String KEY_LAUNCHER_THEME = "launcher.theme";
  static final String KEY_LAUNCHER_RESTORE_LAST_PROJECT = "launcher.restoreLastProject";
  static final String KEY_LAUNCHER_LAST_PROJECT_PATH = "launcher.lastProjectPath";
  static final String KEY_LAUNCHER_KEEP_OPEN_AFTER_EDITOR_LAUNCH =
      "launcher.keepOpenAfterEditorLaunch";
  static final String KEY_LAUNCHER_CONFIRM_OPEN_EDITOR = "launcher.confirmOpenEditor";
  static final String KEY_LAUNCHER_CONFIRM_RUN_PROJECT = "launcher.confirmRunProject";
  static final String KEY_LAUNCHER_RUNTIME_PERF_HUD = "launcher.runtimePerfHud";
  static final String KEY_GRADLE_SKIP_TESTS_ON_RUN = "gradle.skipTestsOnRun";
  static final String KEY_GRAPHICS_MODE = "graphics.mode";
  static final String KEY_LAST_SEEN_WHATS_NEW_VERSION = "whatsNew.lastSeenVersion";
  static final String KEY_PANEL_PREFIX = "panel.";
  static final String KEY_PANEL_SUFFIX = ".placement";
  static final String KEY_CHOOSER_SUFFIX = ".chooserVisible";
  static final String KEY_STATUS_BAR_PREFIX = "statusBar.";
  static final String KEY_STATUS_BAR_SUFFIX = ".visible";
  static final String KEY_CENTER_DIVIDER_LEFT = "centerDividerLeft";
  static final String KEY_CENTER_DIVIDER_RIGHT = "centerDividerRight";
  static final String KEY_ACTIVE_LEFT_TAB = "activeLeftTab";
  static final String KEY_ACTIVE_RIGHT_TAB = "activeRightTab";

  private final Path preferencesFile;
  /** Whether the file could not be read or copied, so that saving would lose what is in it. */
  private boolean saveBlocked;

  /** Uses the file in the user's home folder. */
  public EditorPreferencesStore() {
    this(defaultPreferencesPath());
  }

  /** Uses another file, or none if it is {@code null}. */
  public EditorPreferencesStore(Path preferencesFile) {
    this.preferencesFile = preferencesFile;
  }

  /** Returns the file, which may not exist yet. */
  public Path preferencesFile() {
    return preferencesFile;
  }

  /**
   * Reads the preferences. A file that can't be read gives the defaults, so that the editor still starts, and a
   * copy of it is kept.
   */
  public EditorPreferences load() {
    Properties props = new Properties();
    saveBlocked = false;
    if (preferencesFile != null && Files.isRegularFile(preferencesFile)) {
      try {
        props = PropertiesFiles.load(preferencesFile);
      } catch (IOException e) {
        log.warn("The preferences in {} could not be read; using the defaults", preferencesFile, e);
        saveBlocked = !PropertiesFiles.keepUnreadableCopy(preferencesFile);
      }
    }
    return fromProperties(props);
  }

  /**
   * Writes the preferences.
   *
   * @throws IOException if they were not saved, also because the last {@link #load()} could neither read nor copy
   *     the file
   */
  public void save(EditorPreferences preferences) throws IOException {
    if (preferencesFile == null || preferences == null) return;
    if (saveBlocked && Files.exists(preferencesFile)) {
      if (!PropertiesFiles.keepUnreadableCopy(preferencesFile)) {
        throw new IOException("The existing preferences could not be read or copied: " + preferencesFile);
      }
      saveBlocked = false;
    }
    Path parent = preferencesFile.getParent();
    if (parent != null) Files.createDirectories(parent);
    Properties props = toProperties(preferences);
    EditorFiles.storeProperties(preferencesFile, props, "JVN Editor Preferences");
  }

  /** Returns the file in the user's home folder. */
  static Path defaultPreferencesPath() {
    return Path.of(
        System.getProperty("user.home", "."),
        ".jvn-editor",
        "editor-preferences.properties");
  }

  /** Returns the properties for all settings. {@code null} gives none. */
  static Properties toProperties(EditorPreferences preferences) {
    Properties props = new Properties();
    if (preferences == null) return props;
    props.setProperty(
        KEY_CODE_EDITOR_FONT_SIZE,
        Integer.toString(preferences.getCodeEditorFontSize()));
    props.setProperty(
        KEY_EDITOR_MAX_FPS,
        Integer.toString(preferences.getEditorMaxFps()));
    props.setProperty(
        KEY_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD,
        Integer.toString(preferences.getLargeTimelineBlockActionThreshold()));
    props.setProperty(
        KEY_EDITOR_THEME,
        preferences.getEditorTheme());
    props.setProperty(
        KEY_SHOW_WELCOME_ON_STARTUP,
        Boolean.toString(preferences.isShowWelcomeOnStartup()));
    props.setProperty(
        KEY_LOAD_SIDEBAR_EXTENSIONS_ON_DEMAND,
        Boolean.toString(preferences.isLoadSidebarExtensionsOnDemand()));
    props.setProperty(
        KEY_AUTO_SAVE_BEFORE_RUN,
        Boolean.toString(preferences.isAutoSaveBeforeRun()));
    props.setProperty(
        KEY_EDITOR_RUNTIME_PERF_HUD,
        Boolean.toString(preferences.isEditorRuntimePerfHud()));
    props.setProperty(
        KEY_EDITOR_CONFIRM_RUN_PROJECT,
        Boolean.toString(preferences.isEditorConfirmRunProject()));
    props.setProperty(
        KEY_VNS_WORD_WRAP_BY_DEFAULT,
        Boolean.toString(preferences.isVnsWordWrapByDefault()));
    props.setProperty(
        KEY_VNS_MINIMAP_VISIBLE,
        Boolean.toString(preferences.isVnsMinimapVisible()));
    props.setProperty(
        KEY_DEFAULT_TEXT_EDITOR,
        preferences.getDefaultTextEditor());
    props.setProperty(
        KEY_CUSTOM_TEXT_EDITOR_COMMAND,
        preferences.getCustomTextEditorCommand());
    props.setProperty(
        KEY_LAUNCHER_THEME,
        preferences.getLauncherTheme());
    props.setProperty(
        KEY_LAUNCHER_RESTORE_LAST_PROJECT,
        Boolean.toString(preferences.isLauncherRestoreLastProject()));
    props.setProperty(
        KEY_LAUNCHER_LAST_PROJECT_PATH,
        preferences.getLauncherLastProjectPath());
    props.setProperty(
        KEY_LAUNCHER_KEEP_OPEN_AFTER_EDITOR_LAUNCH,
        Boolean.toString(preferences.isLauncherKeepOpenAfterEditorLaunch()));
    props.setProperty(
        KEY_LAUNCHER_CONFIRM_OPEN_EDITOR,
        Boolean.toString(preferences.isLauncherConfirmOpenEditor()));
    props.setProperty(
        KEY_LAUNCHER_CONFIRM_RUN_PROJECT,
        Boolean.toString(preferences.isLauncherConfirmRunProject()));
    props.setProperty(
        KEY_LAUNCHER_RUNTIME_PERF_HUD,
        Boolean.toString(preferences.isLauncherRuntimePerfHud()));
    props.setProperty(
        KEY_GRADLE_SKIP_TESTS_ON_RUN,
        Boolean.toString(preferences.isGradleSkipTestsOnRun()));
    props.setProperty(KEY_GRAPHICS_MODE, preferences.getGraphicsMode());
    props.setProperty(
        KEY_LAST_SEEN_WHATS_NEW_VERSION,
        preferences.getLastSeenWhatsNewVersion());
    for (EditorSidebarPanel panel : EditorSidebarPanel.values()) {
      props.setProperty(
          KEY_PANEL_PREFIX + panel.key() + KEY_PANEL_SUFFIX,
          preferences.getPlacement(panel).name());
      props.setProperty(
          KEY_PANEL_PREFIX + panel.key() + KEY_CHOOSER_SUFFIX,
          Boolean.toString(preferences.isVisibleInChooser(panel)));
    }
    for (EditorStatusBarSegment segment : EditorStatusBarSegment.values()) {
      props.setProperty(
          KEY_STATUS_BAR_PREFIX + segment.key() + KEY_STATUS_BAR_SUFFIX,
          Boolean.toString(preferences.isStatusBarSegmentVisible(segment)));
    }
    props.setProperty(KEY_CENTER_DIVIDER_LEFT, Double.toString(preferences.getCenterDividerLeft()));
    props.setProperty(KEY_CENTER_DIVIDER_RIGHT, Double.toString(preferences.getCenterDividerRight()));
    props.setProperty(KEY_ACTIVE_LEFT_TAB, preferences.getActiveLeftTab());
    props.setProperty(KEY_ACTIVE_RIGHT_TAB, preferences.getActiveRightTab());
    return props;
  }

  /**
   * Returns settings from properties. Each one that is missing or invalid gets its default or the nearest
   * allowed value. {@code null} gives the defaults.
   */
  static EditorPreferences fromProperties(Properties props) {
    EditorPreferences preferences = EditorPreferences.defaults();
    if (props == null) return preferences;
    preferences.setCodeEditorFontSize(parseInt(
        props.getProperty(KEY_CODE_EDITOR_FONT_SIZE),
        EditorPreferences.DEFAULT_CODE_EDITOR_FONT_SIZE));
    preferences.setEditorMaxFps(parseInt(
        props.getProperty(KEY_EDITOR_MAX_FPS),
        EditorPreferences.DEFAULT_EDITOR_MAX_FPS));
    preferences.setLargeTimelineBlockActionThreshold(parseInt(
        props.getProperty(KEY_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD),
        EditorPreferences.DEFAULT_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD));
    preferences.setEditorTheme(props.getProperty(
        KEY_EDITOR_THEME,
        EditorPreferences.LAUNCHER_THEME_DARK));
    preferences.setShowWelcomeOnStartup(Boolean.parseBoolean(
        props.getProperty(KEY_SHOW_WELCOME_ON_STARTUP, "true")));
    preferences.setLoadSidebarExtensionsOnDemand(parseBoolean(
        props.getProperty(KEY_LOAD_SIDEBAR_EXTENSIONS_ON_DEMAND), true));
    preferences.setAutoSaveBeforeRun(parseBoolean(
        props.getProperty(KEY_AUTO_SAVE_BEFORE_RUN), true));
    preferences.setEditorRuntimePerfHud(parseBoolean(
        props.getProperty(KEY_EDITOR_RUNTIME_PERF_HUD), true));
    preferences.setEditorConfirmRunProject(parseBoolean(
        props.getProperty(KEY_EDITOR_CONFIRM_RUN_PROJECT), false));
    preferences.setVnsWordWrapByDefault(parseBoolean(
        props.getProperty(KEY_VNS_WORD_WRAP_BY_DEFAULT), false));
    preferences.setVnsMinimapVisible(parseBoolean(
        props.getProperty(KEY_VNS_MINIMAP_VISIBLE), true));
    preferences.setDefaultTextEditor(props.getProperty(
        KEY_DEFAULT_TEXT_EDITOR,
        EditorPreferences.TEXT_EDITOR_JVN));
    preferences.setCustomTextEditorCommand(props.getProperty(
        KEY_CUSTOM_TEXT_EDITOR_COMMAND,
        ""));
    preferences.setLauncherTheme(props.getProperty(
        KEY_LAUNCHER_THEME,
        EditorPreferences.LAUNCHER_THEME_DARK));
    preferences.setLauncherRestoreLastProject(parseBoolean(
        props.getProperty(KEY_LAUNCHER_RESTORE_LAST_PROJECT), true));
    preferences.setLauncherLastProjectPath(props.getProperty(
        KEY_LAUNCHER_LAST_PROJECT_PATH,
        ""));
    preferences.setLauncherKeepOpenAfterEditorLaunch(parseBoolean(
        props.getProperty(KEY_LAUNCHER_KEEP_OPEN_AFTER_EDITOR_LAUNCH), false));
    preferences.setLauncherConfirmOpenEditor(parseBoolean(
        props.getProperty(KEY_LAUNCHER_CONFIRM_OPEN_EDITOR), false));
    preferences.setLauncherConfirmRunProject(parseBoolean(
        props.getProperty(KEY_LAUNCHER_CONFIRM_RUN_PROJECT), false));
    preferences.setLauncherRuntimePerfHud(parseBoolean(
        props.getProperty(KEY_LAUNCHER_RUNTIME_PERF_HUD), true));
    preferences.setGradleSkipTestsOnRun(parseBoolean(
        props.getProperty(KEY_GRADLE_SKIP_TESTS_ON_RUN), true));
    preferences.setGraphicsMode(props.getProperty(
        KEY_GRAPHICS_MODE, EditorPreferences.GRAPHICS_MODE_AUTO));
    preferences.setLastSeenWhatsNewVersion(props.getProperty(
        KEY_LAST_SEEN_WHATS_NEW_VERSION,
        ""));
    for (EditorSidebarPanel panel : EditorSidebarPanel.values()) {
      String key = KEY_PANEL_PREFIX + panel.key() + KEY_PANEL_SUFFIX;
      EditorPanelPlacement placement = parsePlacement(props.getProperty(key), panel.defaultPlacement());
      preferences.setPlacement(panel, placement);
      String chooserKey = KEY_PANEL_PREFIX + panel.key() + KEY_CHOOSER_SUFFIX;
      preferences.setVisibleInChooser(
          panel,
          parseBoolean(props.getProperty(chooserKey), panel.defaultVisibleInChooser()));
    }
    for (EditorStatusBarSegment segment : EditorStatusBarSegment.values()) {
      String key = KEY_STATUS_BAR_PREFIX + segment.key() + KEY_STATUS_BAR_SUFFIX;
      preferences.setStatusBarSegmentVisible(
          segment,
          parseBoolean(props.getProperty(key), segment.defaultVisible()));
    }
    preferences.setCenterDividerLeft(TextValues.parseDouble(props.getProperty(KEY_CENTER_DIVIDER_LEFT), 0.22));
    preferences.setCenterDividerRight(TextValues.parseDouble(props.getProperty(KEY_CENTER_DIVIDER_RIGHT), 0.78));
    preferences.setActiveLeftTab(props.getProperty(KEY_ACTIVE_LEFT_TAB, ""));
    preferences.setActiveRightTab(props.getProperty(KEY_ACTIVE_RIGHT_TAB, ""));
    return preferences;
  }

  /** Returns a whole number, or the fallback if it is missing or invalid. */
  private static int parseInt(String raw, int fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return Integer.parseInt(raw.trim());
    } catch (NumberFormatException ignored) {
// reason: malformed numeric text input; caller uses fallback value
      return fallback;
    }
  }

  /** Returns a place by its name in any case, or the fallback if it is missing or unknown. */
  private static EditorPanelPlacement parsePlacement(
      String raw, EditorPanelPlacement fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      return EditorPanelPlacement.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ignored) {
            // reason: invalid argument from untrusted input; caller handles absent result
      return fallback;
    }
  }

  /** Returns a value that is written as {@code true} or {@code false} in any case, otherwise the fallback. */
  private static boolean parseBoolean(String raw, boolean fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String normalized = raw.trim().toLowerCase(Locale.ROOT);
    if ("true".equals(normalized)) return true;
    if ("false".equals(normalized)) return false;
    return fallback;
  }
}
