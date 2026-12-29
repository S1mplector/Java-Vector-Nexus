package com.jvn.editor.ui;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** The user's settings for the editor and launcher. {@link EditorPreferencesStore} reads and writes them. */
public final class EditorPreferences {
  public static final int DEFAULT_CODE_EDITOR_FONT_SIZE = 13;
  public static final int MIN_CODE_EDITOR_FONT_SIZE = 10;
  public static final int MAX_CODE_EDITOR_FONT_SIZE = 28;
  /** Frame rate limit of the editor in frames per second; 0 means none. */
  public static final int DEFAULT_EDITOR_MAX_FPS = 0;  // 0 = uncapped (match display rate)
  public static final int MIN_EDITOR_MAX_FPS = 0;
  public static final int MAX_EDITOR_MAX_FPS = 240;
  // Counted as parsed keyframes/cues (roughly 2 per authored action with a
  // nonzero duration, 1 for an instant change) — not a literal script-line tally.
  /**
   * Length from which a timeline block in a script counts as large. The unit is keyframes and cues after
   * parsing: about two for each action that takes time, and one for a sudden change.
   */
  public static final int DEFAULT_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 40;
  public static final int MIN_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 10;
  public static final int MAX_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 400;
  /** Opens text files in the editor itself. */
  public static final String TEXT_EDITOR_JVN = "jvn";
  /** Opens text files in the program that the system uses for them. */
  public static final String TEXT_EDITOR_SYSTEM = "system";
  /** Opens text files with the command that the user has entered. */
  public static final String TEXT_EDITOR_CUSTOM = "custom";
  public static final String LAUNCHER_THEME_DARK = "dark";
  public static final String LAUNCHER_THEME_LIGHT = "light";
  /** Lets JavaFX decide whether to draw with the graphics card. */
  public static final String GRAPHICS_MODE_AUTO = "auto";
  /** Asks for drawing with the graphics card. */
  public static final String GRAPHICS_MODE_HARDWARE = "hardware";
  /** Draws without the graphics card. */
  public static final String GRAPHICS_MODE_SOFTWARE = "software";

  private int codeEditorFontSize;
  private int editorMaxFps = DEFAULT_EDITOR_MAX_FPS;
  private int largeTimelineBlockActionThreshold = DEFAULT_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD;
  private String editorTheme;
  private boolean showWelcomeOnStartup;
  private boolean loadSidebarExtensionsOnDemand;
  private boolean autoSaveBeforeRun;
  private boolean editorRuntimePerfHud;
  private boolean editorConfirmRunProject;
  private boolean vnsWordWrapByDefault;
  private boolean vnsMinimapVisible = true;
  private String defaultTextEditor;
  private String customTextEditorCommand;
  private String launcherTheme;
  private boolean launcherRestoreLastProject;
  private String launcherLastProjectPath;
  private boolean launcherKeepOpenAfterEditorLaunch;
  private boolean launcherConfirmOpenEditor;
  private boolean launcherConfirmRunProject;
  private boolean launcherRuntimePerfHud;
  private boolean gradleSkipTestsOnRun;
  private String graphicsMode = GRAPHICS_MODE_AUTO;
  private String lastSeenWhatsNewVersion = "";
  /** Place of each panel. */
  private final EnumMap<EditorSidebarPanel, EditorPanelPlacement> panelPlacements =
      new EnumMap<>(EditorSidebarPanel.class);
  /** Whether each panel is offered in the list of panels. */
  private final EnumMap<EditorSidebarPanel, Boolean> chooserVisibility =
      new EnumMap<>(EditorSidebarPanel.class);
  /** Whether each part of the status bar is shown. */
  private final EnumMap<EditorStatusBarSegment, Boolean> statusBarVisibility =
      new EnumMap<>(EditorStatusBarSegment.class);

  /** Position of the divider after the left sidebar, as a share of the width. */
  private double centerDividerLeft = 0.22;
  private double centerDividerRight = 0.78;
  /** Name of the tab that was selected in the left sidebar, or an empty text. */
  private String activeLeftTab = "";
  private String activeRightTab = "";

  /** Creates the default settings. */
  public EditorPreferences() {
    this(
        DEFAULT_CODE_EDITOR_FONT_SIZE,
        LAUNCHER_THEME_DARK,
        true,
        true,
        true,
        true,
        false,
        TEXT_EDITOR_JVN,
        "",
        LAUNCHER_THEME_DARK,
        true,
        "",
        false,
        false,
        false,
        true,
        true,
        EditorSidebarPanel.defaultPlacements(),
        EditorSidebarPanel.defaultChooserVisibility());
  }

  /**
   * Creates settings with these values. Invalid ones are replaced by the nearest allowed value or the default.
   * Settings that aren't listed here start with their default.
   *
   * @param placements places that differ from the default; may be {@code null}
   * @param chooserVisibility panels whose visibility in the list differs from the default; may be {@code null}
   */
  public EditorPreferences(
      int codeEditorFontSize,
      String editorTheme,
      boolean showWelcomeOnStartup,
      boolean loadSidebarExtensionsOnDemand,
      boolean autoSaveBeforeRun,
      boolean editorRuntimePerfHud,
      boolean editorConfirmRunProject,
      String defaultTextEditor,
      String customTextEditorCommand,
      String launcherTheme,
      boolean launcherRestoreLastProject,
      String launcherLastProjectPath,
      boolean launcherKeepOpenAfterEditorLaunch,
      boolean launcherConfirmOpenEditor,
      boolean launcherConfirmRunProject,
      boolean launcherRuntimePerfHud,
      boolean gradleSkipTestsOnRun,
      Map<EditorSidebarPanel, EditorPanelPlacement> placements,
      Map<EditorSidebarPanel, Boolean> chooserVisibility) {
    this.codeEditorFontSize =
        clampCodeEditorFontSize(codeEditorFontSize);
    this.editorTheme = normalizeTheme(editorTheme);
    this.showWelcomeOnStartup = showWelcomeOnStartup;
    this.loadSidebarExtensionsOnDemand = loadSidebarExtensionsOnDemand;
    this.autoSaveBeforeRun = autoSaveBeforeRun;
    this.editorRuntimePerfHud = editorRuntimePerfHud;
    this.editorConfirmRunProject = editorConfirmRunProject;
    this.defaultTextEditor = normalizeTextEditor(defaultTextEditor);
    this.customTextEditorCommand = cleanText(customTextEditorCommand);
    this.launcherTheme = normalizeLauncherTheme(launcherTheme);
    this.launcherRestoreLastProject = launcherRestoreLastProject;
    this.launcherLastProjectPath = cleanPathText(launcherLastProjectPath);
    this.launcherKeepOpenAfterEditorLaunch = launcherKeepOpenAfterEditorLaunch;
    this.launcherConfirmOpenEditor = launcherConfirmOpenEditor;
    this.launcherConfirmRunProject = launcherConfirmRunProject;
    this.launcherRuntimePerfHud = launcherRuntimePerfHud;
    this.gradleSkipTestsOnRun = gradleSkipTestsOnRun;
    panelPlacements.putAll(EditorSidebarPanel.defaultPlacements());
    this.chooserVisibility.putAll(EditorSidebarPanel.defaultChooserVisibility());
    for (EditorStatusBarSegment segment : EditorStatusBarSegment.values()) {
      statusBarVisibility.put(segment, segment.defaultVisible());
    }
    if (placements != null) {
      for (Map.Entry<EditorSidebarPanel, EditorPanelPlacement> entry : placements.entrySet()) {
        if (entry.getKey() == null || entry.getValue() == null) continue;
        panelPlacements.put(entry.getKey(), entry.getValue());
      }
    }
    if (chooserVisibility != null) {
      for (Map.Entry<EditorSidebarPanel, Boolean> entry : chooserVisibility.entrySet()) {
        if (entry.getKey() == null || entry.getValue() == null) continue;
        this.chooserVisibility.put(entry.getKey(), entry.getValue());
      }
    }
  }

  /** Returns new default settings. */
  public static EditorPreferences defaults() {
    return new EditorPreferences();
  }

  public int getCodeEditorFontSize() {
    return codeEditorFontSize;
  }

  /** Sets the font size of the code editors. It is limited to its range. */
  public void setCodeEditorFontSize(int codeEditorFontSize) {
    this.codeEditorFontSize = clampCodeEditorFontSize(codeEditorFontSize);
  }

  public int getEditorMaxFps() {
    return editorMaxFps;
  }

  /** Sets the frame rate limit of the editor, at most {@link #MAX_EDITOR_MAX_FPS}. 0 or less removes the limit. */
  public void setEditorMaxFps(int editorMaxFps) {
    // 0 = uncapped; any positive value is clamped to [15, MAX]
    if (editorMaxFps <= 0) {
      this.editorMaxFps = 0;
    } else {
      this.editorMaxFps = Math.min(editorMaxFps, MAX_EDITOR_MAX_FPS);
    }
  }

  public int getLargeTimelineBlockActionThreshold() {
    return largeTimelineBlockActionThreshold;
  }

  /** Sets the length from which a timeline block counts as large. It is limited to its range. */
  public void setLargeTimelineBlockActionThreshold(int largeTimelineBlockActionThreshold) {
    this.largeTimelineBlockActionThreshold = Math.max(
        MIN_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD,
        Math.min(MAX_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD, largeTimelineBlockActionThreshold));
  }

  public String getEditorTheme() {
    return editorTheme;
  }

  /** Sets the color theme. Anything but {@code light} means dark. */
  public void setEditorTheme(String editorTheme) {
    this.editorTheme = normalizeTheme(editorTheme);
  }

  public boolean isShowWelcomeOnStartup() {
    return showWelcomeOnStartup;
  }

  public void setShowWelcomeOnStartup(boolean showWelcomeOnStartup) {
    this.showWelcomeOnStartup = showWelcomeOnStartup;
  }

  /** Returns whether only the project panel is opened at startup, and the others when the user asks for them. */
  public boolean isLoadSidebarExtensionsOnDemand() {
    return loadSidebarExtensionsOnDemand;
  }

  public void setLoadSidebarExtensionsOnDemand(boolean loadSidebarExtensionsOnDemand) {
    this.loadSidebarExtensionsOnDemand = loadSidebarExtensionsOnDemand;
  }

  /** Returns whether changed files are saved before the project is run. */
  public boolean isAutoSaveBeforeRun() {
    return autoSaveBeforeRun;
  }

  public void setAutoSaveBeforeRun(boolean autoSaveBeforeRun) {
    this.autoSaveBeforeRun = autoSaveBeforeRun;
  }

  /** Returns whether a game that is started from the editor shows its performance. */
  public boolean isEditorRuntimePerfHud() {
    return editorRuntimePerfHud;
  }

  public void setEditorRuntimePerfHud(boolean editorRuntimePerfHud) {
    this.editorRuntimePerfHud = editorRuntimePerfHud;
  }

  /** Returns whether the user must confirm before the editor runs the project. */
  public boolean isEditorConfirmRunProject() {
    return editorConfirmRunProject;
  }

  public void setEditorConfirmRunProject(boolean editorConfirmRunProject) {
    this.editorConfirmRunProject = editorConfirmRunProject;
  }

  public boolean isVnsWordWrapByDefault() {
    return vnsWordWrapByDefault;
  }

  public void setVnsWordWrapByDefault(boolean vnsWordWrapByDefault) {
    this.vnsWordWrapByDefault = vnsWordWrapByDefault;
  }

  /** Returns whether script editors show the small overview of the whole text. */
  public boolean isVnsMinimapVisible() {
    return vnsMinimapVisible;
  }

  public void setVnsMinimapVisible(boolean vnsMinimapVisible) {
    this.vnsMinimapVisible = vnsMinimapVisible;
  }

  public String getDefaultTextEditor() {
    return defaultTextEditor;
  }

  /** Sets how text files are opened. Unknown values mean {@link #TEXT_EDITOR_JVN}. */
  public void setDefaultTextEditor(String defaultTextEditor) {
    this.defaultTextEditor = normalizeTextEditor(defaultTextEditor);
  }

  /** Returns the command for {@link #TEXT_EDITOR_CUSTOM}, or an empty text. */
  public String getCustomTextEditorCommand() {
    return customTextEditorCommand;
  }

  public void setCustomTextEditorCommand(String customTextEditorCommand) {
    this.customTextEditorCommand = cleanText(customTextEditorCommand);
  }

  public String getLauncherTheme() {
    return launcherTheme;
  }

  /** Sets the color theme of the launcher. Anything but {@code light} means dark. */
  public void setLauncherTheme(String launcherTheme) {
    this.launcherTheme = normalizeLauncherTheme(launcherTheme);
  }

  public boolean isLauncherRestoreLastProject() {
    return launcherRestoreLastProject;
  }

  public void setLauncherRestoreLastProject(boolean launcherRestoreLastProject) {
    this.launcherRestoreLastProject = launcherRestoreLastProject;
  }

  /** Returns the folder of the last project in the launcher, or an empty text. */
  public String getLauncherLastProjectPath() {
    return launcherLastProjectPath;
  }

  /** Sets the folder of the last project. Spaces around it are kept, because they can be part of its name. */
  public void setLauncherLastProjectPath(String launcherLastProjectPath) {
    this.launcherLastProjectPath = cleanPathText(launcherLastProjectPath);
  }

  public boolean isLauncherKeepOpenAfterEditorLaunch() {
    return launcherKeepOpenAfterEditorLaunch;
  }

  public void setLauncherKeepOpenAfterEditorLaunch(boolean launcherKeepOpenAfterEditorLaunch) {
    this.launcherKeepOpenAfterEditorLaunch = launcherKeepOpenAfterEditorLaunch;
  }

  public boolean isLauncherConfirmOpenEditor() {
    return launcherConfirmOpenEditor;
  }

  public void setLauncherConfirmOpenEditor(boolean launcherConfirmOpenEditor) {
    this.launcherConfirmOpenEditor = launcherConfirmOpenEditor;
  }

  public boolean isLauncherConfirmRunProject() {
    return launcherConfirmRunProject;
  }

  public void setLauncherConfirmRunProject(boolean launcherConfirmRunProject) {
    this.launcherConfirmRunProject = launcherConfirmRunProject;
  }

  /** Returns whether a game that is started from the launcher shows its performance. */
  public boolean isLauncherRuntimePerfHud() {
    return launcherRuntimePerfHud;
  }

  public void setLauncherRuntimePerfHud(boolean launcherRuntimePerfHud) {
    this.launcherRuntimePerfHud = launcherRuntimePerfHud;
  }

  /** Returns whether tests are skipped when a project is run. */
  public boolean isGradleSkipTestsOnRun() {
    return gradleSkipTestsOnRun;
  }

  public void setGradleSkipTestsOnRun(boolean gradleSkipTestsOnRun) {
    this.gradleSkipTestsOnRun = gradleSkipTestsOnRun;
  }

  public String getGraphicsMode() {
    return graphicsMode;
  }

  /**
   * Sets how the windows are drawn. Unknown values mean {@link #GRAPHICS_MODE_AUTO}. JavaFX makes this choice
   * when it starts, so a change doesn't affect the running program.
   */
  public void setGraphicsMode(String graphicsMode) {
    this.graphicsMode = normalizeGraphicsMode(graphicsMode);
  }

  /** Returns the version whose changes the user has already seen, or an empty text. */
  public String getLastSeenWhatsNewVersion() {
    return lastSeenWhatsNewVersion;
  }

  public void setLastSeenWhatsNewVersion(String lastSeenWhatsNewVersion) {
    this.lastSeenWhatsNewVersion = cleanText(lastSeenWhatsNewVersion);
  }

  /** Returns where a panel is docked. Panels that can't be docked, and {@code null}, are always hidden. */
  public EditorPanelPlacement getPlacement(EditorSidebarPanel panel) {
    if (panel == null) return EditorPanelPlacement.HIDDEN;
    EditorPanelPlacement placement = panelPlacements.getOrDefault(panel, panel.defaultPlacement());
    if (!panel.supportsDocking() && placement != EditorPanelPlacement.HIDDEN) {
      return EditorPanelPlacement.HIDDEN;
    }
    return placement;
  }

  /** Sets where a panel is docked. A panel that can't be docked becomes hidden. {@code null} is ignored. */
  public void setPlacement(EditorSidebarPanel panel, EditorPanelPlacement placement) {
    if (panel == null || placement == null) return;
    if (!panel.supportsDocking() && placement != EditorPanelPlacement.HIDDEN) {
      placement = EditorPanelPlacement.HIDDEN;
    }
    panelPlacements.put(panel, placement);
  }

  /** Returns a copy of the places of all panels. */
  public EnumMap<EditorSidebarPanel, EditorPanelPlacement> copyPlacements() {
    return new EnumMap<>(panelPlacements);
  }

  /** Returns whether a panel is offered in the list of panels. */
  public boolean isVisibleInChooser(EditorSidebarPanel panel) {
    if (panel == null) return false;
    return chooserVisibility.getOrDefault(panel, panel.defaultVisibleInChooser());
  }

  public void setVisibleInChooser(EditorSidebarPanel panel, boolean visible) {
    if (panel == null) return;
    chooserVisibility.put(panel, visible);
  }

  /** Returns a copy of which panels are offered in the list. */
  public EnumMap<EditorSidebarPanel, Boolean> copyChooserVisibility() {
    return new EnumMap<>(chooserVisibility);
  }

  /** Returns whether a part of the status bar is shown. */
  public boolean isStatusBarSegmentVisible(EditorStatusBarSegment segment) {
    if (segment == null) return false;
    return statusBarVisibility.getOrDefault(segment, segment.defaultVisible());
  }

  public void setStatusBarSegmentVisible(EditorStatusBarSegment segment, boolean visible) {
    if (segment == null) return;
    statusBarVisibility.put(segment, visible);
  }

  /** Returns a copy of which parts of the status bar are shown. */
  public EnumMap<EditorStatusBarSegment, Boolean> copyStatusBarVisibility() {
    return new EnumMap<>(statusBarVisibility);
  }

  /** Returns the position of the divider after the left sidebar, as a share of the width. */
  public double getCenterDividerLeft() {
    return centerDividerLeft;
  }

  public void setCenterDividerLeft(double centerDividerLeft) {
    this.centerDividerLeft = centerDividerLeft;
  }

  /** Returns the position of the divider before the right sidebar, as a share of the width. */
  public double getCenterDividerRight() {
    return centerDividerRight;
  }

  public void setCenterDividerRight(double centerDividerRight) {
    this.centerDividerRight = centerDividerRight;
  }

  public String getActiveLeftTab() {
    return activeLeftTab;
  }

  public void setActiveLeftTab(String activeLeftTab) {
    this.activeLeftTab = cleanText(activeLeftTab);
  }

  public String getActiveRightTab() {
    return activeRightTab;
  }

  public void setActiveRightTab(String activeRightTab) {
    this.activeRightTab = cleanText(activeRightTab);
  }

  /** Returns an independent copy with all settings. */
  public EditorPreferences copy() {
    EditorPreferences c = new EditorPreferences(
        codeEditorFontSize,
        editorTheme,
        showWelcomeOnStartup,
        loadSidebarExtensionsOnDemand,
        autoSaveBeforeRun,
        editorRuntimePerfHud,
        editorConfirmRunProject,
        defaultTextEditor,
        customTextEditorCommand,
        launcherTheme,
        launcherRestoreLastProject,
        launcherLastProjectPath,
        launcherKeepOpenAfterEditorLaunch,
        launcherConfirmOpenEditor,
        launcherConfirmRunProject,
        launcherRuntimePerfHud,
        gradleSkipTestsOnRun,
        panelPlacements,
        chooserVisibility);
    c.editorMaxFps = this.editorMaxFps;
    c.largeTimelineBlockActionThreshold = this.largeTimelineBlockActionThreshold;
    c.vnsWordWrapByDefault = this.vnsWordWrapByDefault;
    c.vnsMinimapVisible = this.vnsMinimapVisible;
    c.centerDividerLeft = this.centerDividerLeft;
    c.centerDividerRight = this.centerDividerRight;
    c.activeLeftTab = this.activeLeftTab;
    c.activeRightTab = this.activeRightTab;
    c.lastSeenWhatsNewVersion = this.lastSeenWhatsNewVersion;
    c.graphicsMode = this.graphicsMode;
    c.statusBarVisibility.clear();
    c.statusBarVisibility.putAll(this.statusBarVisibility);
    return c;
  }

  /** Returns the font size limited to its range. */
  public static int clampCodeEditorFontSize(int value) {
    return Math.max(MIN_CODE_EDITOR_FONT_SIZE, Math.min(MAX_CODE_EDITOR_FONT_SIZE, value));
  }

  /** Returns the matching way to open text files, or {@link #TEXT_EDITOR_JVN} for anything unknown. */
  public static String normalizeTextEditor(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    if (TEXT_EDITOR_SYSTEM.equals(normalized)) return TEXT_EDITOR_SYSTEM;
    if (TEXT_EDITOR_CUSTOM.equals(normalized)) return TEXT_EDITOR_CUSTOM;
    return TEXT_EDITOR_JVN;
  }

  /** Returns {@code light} or, for anything else, {@code dark}. */
  public static String normalizeLauncherTheme(String value) {
    return normalizeTheme(value);
  }

  /** Returns {@code light} or, for anything else, {@code dark}. */
  public static String normalizeEditorTheme(String value) {
    return normalizeTheme(value);
  }

  /** Returns the matching way of drawing, or {@link #GRAPHICS_MODE_AUTO} for anything unknown. */
  public static String normalizeGraphicsMode(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    if (GRAPHICS_MODE_HARDWARE.equals(normalized)) return GRAPHICS_MODE_HARDWARE;
    if (GRAPHICS_MODE_SOFTWARE.equals(normalized)) return GRAPHICS_MODE_SOFTWARE;
    return GRAPHICS_MODE_AUTO;
  }

  /** Returns {@code light} or, for anything else, {@code dark}. */
  private static String normalizeTheme(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    return LAUNCHER_THEME_LIGHT.equals(normalized) ? LAUNCHER_THEME_LIGHT : LAUNCHER_THEME_DARK;
  }

  /** Returns a path as it is, or an empty text if it is blank or {@code null}. */
  private static String cleanPathText(String value) {
    return value == null || value.isBlank() ? "" : value;
  }

  /** Returns a text without spaces around it, or an empty one for {@code null}. */
  private static String cleanText(String value) {
    return value == null ? "" : value.trim();
  }
}
