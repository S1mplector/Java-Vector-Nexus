package com.jvn.editor.ui;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** The user's settings for the editor and launcher. {@link EditorPreferencesStore} reads and writes them. */
public final class EditorPreferences {
  public static final int DEFAULT_CODE_EDITOR_FONT_SIZE = 13;
  public static final int MIN_CODE_EDITOR_FONT_SIZE = 10;
  public static final int MAX_CODE_EDITOR_FONT_SIZE = 28;
  public static final int DEFAULT_EDITOR_MAX_FPS = 0;  // 0 = uncapped (match display rate)
  public static final int MIN_EDITOR_MAX_FPS = 0;
  public static final int MAX_EDITOR_MAX_FPS = 240;
  // Counted as parsed keyframes/cues (roughly 2 per authored action with a
  // nonzero duration, 1 for an instant change) — not a literal script-line tally.
  public static final int DEFAULT_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 40;
  public static final int MIN_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 10;
  public static final int MAX_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD = 400;
  public static final String TEXT_EDITOR_JVN = "jvn";
  public static final String TEXT_EDITOR_SYSTEM = "system";
  public static final String TEXT_EDITOR_CUSTOM = "custom";
  public static final String LAUNCHER_THEME_DARK = "dark";
  public static final String LAUNCHER_THEME_LIGHT = "light";
  public static final String GRAPHICS_MODE_AUTO = "auto";
  public static final String GRAPHICS_MODE_HARDWARE = "hardware";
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
  private final EnumMap<EditorSidebarPanel, EditorPanelPlacement> panelPlacements =
      new EnumMap<>(EditorSidebarPanel.class);
  private final EnumMap<EditorSidebarPanel, Boolean> chooserVisibility =
      new EnumMap<>(EditorSidebarPanel.class);
  private final EnumMap<EditorStatusBarSegment, Boolean> statusBarVisibility =
      new EnumMap<>(EditorStatusBarSegment.class);

  private double centerDividerLeft = 0.22;
  private double centerDividerRight = 0.78;
  private String activeLeftTab = "";
  private String activeRightTab = "";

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

  public static EditorPreferences defaults() {
    return new EditorPreferences();
  }

  public int getCodeEditorFontSize() {
    return codeEditorFontSize;
  }

  public void setCodeEditorFontSize(int codeEditorFontSize) {
    this.codeEditorFontSize = clampCodeEditorFontSize(codeEditorFontSize);
  }

  public int getEditorMaxFps() {
    return editorMaxFps;
  }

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

  public void setLargeTimelineBlockActionThreshold(int largeTimelineBlockActionThreshold) {
    this.largeTimelineBlockActionThreshold = Math.max(
        MIN_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD,
        Math.min(MAX_LARGE_TIMELINE_BLOCK_ACTION_THRESHOLD, largeTimelineBlockActionThreshold));
  }

  public String getEditorTheme() {
    return editorTheme;
  }

  public void setEditorTheme(String editorTheme) {
    this.editorTheme = normalizeTheme(editorTheme);
  }

  public boolean isShowWelcomeOnStartup() {
    return showWelcomeOnStartup;
  }

  public void setShowWelcomeOnStartup(boolean showWelcomeOnStartup) {
    this.showWelcomeOnStartup = showWelcomeOnStartup;
  }

  public boolean isLoadSidebarExtensionsOnDemand() {
    return loadSidebarExtensionsOnDemand;
  }

  public void setLoadSidebarExtensionsOnDemand(boolean loadSidebarExtensionsOnDemand) {
    this.loadSidebarExtensionsOnDemand = loadSidebarExtensionsOnDemand;
  }

  public boolean isAutoSaveBeforeRun() {
    return autoSaveBeforeRun;
  }

  public void setAutoSaveBeforeRun(boolean autoSaveBeforeRun) {
    this.autoSaveBeforeRun = autoSaveBeforeRun;
  }

  public boolean isEditorRuntimePerfHud() {
    return editorRuntimePerfHud;
  }

  public void setEditorRuntimePerfHud(boolean editorRuntimePerfHud) {
    this.editorRuntimePerfHud = editorRuntimePerfHud;
  }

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

  public boolean isVnsMinimapVisible() {
    return vnsMinimapVisible;
  }

  public void setVnsMinimapVisible(boolean vnsMinimapVisible) {
    this.vnsMinimapVisible = vnsMinimapVisible;
  }

  public String getDefaultTextEditor() {
    return defaultTextEditor;
  }

  public void setDefaultTextEditor(String defaultTextEditor) {
    this.defaultTextEditor = normalizeTextEditor(defaultTextEditor);
  }

  public String getCustomTextEditorCommand() {
    return customTextEditorCommand;
  }

  public void setCustomTextEditorCommand(String customTextEditorCommand) {
    this.customTextEditorCommand = cleanText(customTextEditorCommand);
  }

  public String getLauncherTheme() {
    return launcherTheme;
  }

  public void setLauncherTheme(String launcherTheme) {
    this.launcherTheme = normalizeLauncherTheme(launcherTheme);
  }

  public boolean isLauncherRestoreLastProject() {
    return launcherRestoreLastProject;
  }

  public void setLauncherRestoreLastProject(boolean launcherRestoreLastProject) {
    this.launcherRestoreLastProject = launcherRestoreLastProject;
  }

  public String getLauncherLastProjectPath() {
    return launcherLastProjectPath;
  }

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

  public boolean isLauncherRuntimePerfHud() {
    return launcherRuntimePerfHud;
  }

  public void setLauncherRuntimePerfHud(boolean launcherRuntimePerfHud) {
    this.launcherRuntimePerfHud = launcherRuntimePerfHud;
  }

  public boolean isGradleSkipTestsOnRun() {
    return gradleSkipTestsOnRun;
  }

  public void setGradleSkipTestsOnRun(boolean gradleSkipTestsOnRun) {
    this.gradleSkipTestsOnRun = gradleSkipTestsOnRun;
  }

  public String getGraphicsMode() {
    return graphicsMode;
  }

  public void setGraphicsMode(String graphicsMode) {
    this.graphicsMode = normalizeGraphicsMode(graphicsMode);
  }

  public String getLastSeenWhatsNewVersion() {
    return lastSeenWhatsNewVersion;
  }

  public void setLastSeenWhatsNewVersion(String lastSeenWhatsNewVersion) {
    this.lastSeenWhatsNewVersion = cleanText(lastSeenWhatsNewVersion);
  }

  public EditorPanelPlacement getPlacement(EditorSidebarPanel panel) {
    if (panel == null) return EditorPanelPlacement.HIDDEN;
    EditorPanelPlacement placement = panelPlacements.getOrDefault(panel, panel.defaultPlacement());
    if (!panel.supportsDocking() && placement != EditorPanelPlacement.HIDDEN) {
      return EditorPanelPlacement.HIDDEN;
    }
    return placement;
  }

  public void setPlacement(EditorSidebarPanel panel, EditorPanelPlacement placement) {
    if (panel == null || placement == null) return;
    if (!panel.supportsDocking() && placement != EditorPanelPlacement.HIDDEN) {
      placement = EditorPanelPlacement.HIDDEN;
    }
    panelPlacements.put(panel, placement);
  }

  public EnumMap<EditorSidebarPanel, EditorPanelPlacement> copyPlacements() {
    return new EnumMap<>(panelPlacements);
  }

  public boolean isVisibleInChooser(EditorSidebarPanel panel) {
    if (panel == null) return false;
    return chooserVisibility.getOrDefault(panel, panel.defaultVisibleInChooser());
  }

  public void setVisibleInChooser(EditorSidebarPanel panel, boolean visible) {
    if (panel == null) return;
    chooserVisibility.put(panel, visible);
  }

  public EnumMap<EditorSidebarPanel, Boolean> copyChooserVisibility() {
    return new EnumMap<>(chooserVisibility);
  }

  public boolean isStatusBarSegmentVisible(EditorStatusBarSegment segment) {
    if (segment == null) return false;
    return statusBarVisibility.getOrDefault(segment, segment.defaultVisible());
  }

  public void setStatusBarSegmentVisible(EditorStatusBarSegment segment, boolean visible) {
    if (segment == null) return;
    statusBarVisibility.put(segment, visible);
  }

  public EnumMap<EditorStatusBarSegment, Boolean> copyStatusBarVisibility() {
    return new EnumMap<>(statusBarVisibility);
  }

  public double getCenterDividerLeft() {
    return centerDividerLeft;
  }

  public void setCenterDividerLeft(double centerDividerLeft) {
    this.centerDividerLeft = centerDividerLeft;
  }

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

  public static int clampCodeEditorFontSize(int value) {
    return Math.max(MIN_CODE_EDITOR_FONT_SIZE, Math.min(MAX_CODE_EDITOR_FONT_SIZE, value));
  }

  public static String normalizeTextEditor(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    if (TEXT_EDITOR_SYSTEM.equals(normalized)) return TEXT_EDITOR_SYSTEM;
    if (TEXT_EDITOR_CUSTOM.equals(normalized)) return TEXT_EDITOR_CUSTOM;
    return TEXT_EDITOR_JVN;
  }

  public static String normalizeLauncherTheme(String value) {
    return normalizeTheme(value);
  }

  public static String normalizeEditorTheme(String value) {
    return normalizeTheme(value);
  }

  public static String normalizeGraphicsMode(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    if (GRAPHICS_MODE_HARDWARE.equals(normalized)) return GRAPHICS_MODE_HARDWARE;
    if (GRAPHICS_MODE_SOFTWARE.equals(normalized)) return GRAPHICS_MODE_SOFTWARE;
    return GRAPHICS_MODE_AUTO;
  }

  private static String normalizeTheme(String value) {
    String normalized = cleanText(value).toLowerCase(Locale.ROOT);
    return LAUNCHER_THEME_LIGHT.equals(normalized) ? LAUNCHER_THEME_LIGHT : LAUNCHER_THEME_DARK;
  }

  private static String cleanPathText(String value) {
    return value == null || value.isBlank() ? "" : value;
  }

  private static String cleanText(String value) {
    return value == null ? "" : value.trim();
  }
}
