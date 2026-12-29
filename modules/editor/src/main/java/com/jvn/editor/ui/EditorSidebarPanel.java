package com.jvn.editor.ui;

import java.util.EnumMap;
import java.util.Map;

/** The side panels of the editor with their names, icons, versions and default places. */
public enum EditorSidebarPanel {
  PROJECT("project", "Project", EditorPanelPlacement.LEFT, true, "icon-panel-project", "project_inspector_orange_transparent.png", "1.8", Maturity.STABLE),
  TIMELINE("timeline", "Story Map", EditorPanelPlacement.HIDDEN, true, "icon-panel-timeline", "timeline_editor_orange_transparent.png", "1.2", Maturity.STABLE),
  INSPECTOR("inspector", "Inspector", EditorPanelPlacement.HIDDEN, false, "icon-panel-inspector", "project_inspector_orange_transparent.png", "1.0", Maturity.STABLE),
  VNS_DIAGNOSTICS("vns_diagnostics", "Diagnostics", EditorPanelPlacement.HIDDEN, true, "icon-panel-diagnostics", "vns_diagnostics_orange_transparent.png", "1.1.1", Maturity.STABLE),
  LABEL_FLOW("label_flow", "Label Flow", EditorPanelPlacement.HIDDEN, false, "icon-panel-flow", "label_flow_inspector_orange_transparent.png", "0.9", Maturity.BETA),
  TIMELINE_OUTLINE("timeline_outline", "Timeline Outline", EditorPanelPlacement.HIDDEN, true, "icon-panel-timeline-outline", null, "0.1", Maturity.ALPHA),
  ASSETS("assets", "Assets", EditorPanelPlacement.HIDDEN, false, "icon-panel-assets", null, "1.0", Maturity.STABLE),
  LAYOUT_LAUNCHER("layout_launcher", "Layout Launcher", EditorPanelPlacement.HIDDEN, true, "icon-panel-layouts", "layout_editor_manager_orange_transparent.png", "0.8", Maturity.BETA),
  STORYBOARD_OVERLAY("storyboard_overlay", "Storyboard Overlay", EditorPanelPlacement.HIDDEN, true, "icon-panel-storyboard", "storyboard_overlay_tool_orange_transparent.png", "0.6", Maturity.BETA),
  LAYERED_IMAGES("layered_images", "Layered Image Visualizer", EditorPanelPlacement.HIDDEN, true, "icon-panel-layered", "layered_image_visualizer_orange_transparent.png", "1.0", Maturity.STABLE),
  IMAGE_ATTRIBUTES("image_attributes", "Image Attributes Tool", EditorPanelPlacement.HIDDEN, false, "icon-panel-image-attributes", null, "0.8", Maturity.BETA),
  IMAGE_TINT("image_tint", "Scene Lighting Studio", EditorPanelPlacement.HIDDEN, true, "icon-panel-image-tint", "scene_lighting_studio_tool_orange_transparent.png", "0.7", Maturity.BETA),
  VERSION_CONTROL("version_control", "Version Control", EditorPanelPlacement.HIDDEN, true, "icon-panel-vcs", "version_control_orange_transparent_v2.png", "1.0", Maturity.STABLE),
  PUPPETEER_LAUNCHER("puppeteer_launcher", "Puppeteer Launcher", EditorPanelPlacement.HIDDEN, true, "icon-panel-puppeteer", "puppetteer_orange_transparent.png", "1.0", Maturity.STABLE),
  SCRIPT_EDITOR("script_editor", "Script Editor", EditorPanelPlacement.HIDDEN, false, "icon-panel-text", "code_editor_orange_transparent.png", "1.0", Maturity.STABLE);

  /** Name in the preferences file. It must not change. */
  private final String key;
  private final String displayName;
  private final EditorPanelPlacement defaultPlacement;
  private final boolean defaultVisibleInChooser;
  private final String iconStyleClass;
  private final String iconAssetName;
  private final String version;
  private final Maturity maturity;

  /**
   * Describes a panel.
   *
   * @param key name in the preferences file
   * @param displayName name shown to the user
   * @param defaultPlacement place until the user changes it
   * @param defaultVisibleInChooser whether the list of panels offers it until the user changes that
   * @param iconStyleClass style class of its icon
   * @param iconAssetName file name of its picture, or {@code null} if it has none
   * @param version version of the panel itself, independent of the editor's
   * @param maturity how finished it is; {@code null} means stable
   */
  EditorSidebarPanel(
      String key,
      String displayName,
      EditorPanelPlacement defaultPlacement,
      boolean defaultVisibleInChooser,
      String iconStyleClass,
      String iconAssetName,
      String version,
      Maturity maturity) {
    this.key = key;
    this.displayName = displayName;
    this.defaultPlacement = defaultPlacement;
    this.defaultVisibleInChooser = defaultVisibleInChooser;
    this.iconStyleClass = iconStyleClass;
    this.iconAssetName = iconAssetName;
    this.version = version;
    this.maturity = maturity == null ? Maturity.STABLE : maturity;
  }

  /** Returns the name used in the preferences file. */
  public String key() {
    return key;
  }

  public String displayName() {
    return displayName;
  }

  /** Returns a short text that tells the user what the panel is for. */
  public String taskDescription() {
    return switch (this) {
      case PROJECT -> "Browse files, build and run the project";
      case TIMELINE -> "Trace story routes and inspect live game caches";
      case INSPECTOR -> "Edit transforms and entity properties";
      case VNS_DIAGNOSTICS -> "Find script errors and warnings";
      case LABEL_FLOW -> "Follow jumps and locate unreachable labels";
      case TIMELINE_OUTLINE -> "Find and copy timeline blocks by duration or text";
      case ASSETS -> "Preview media and manage asset labels";
      case LAYOUT_LAUNCHER -> "Design dialogue boxes, menus and styles";
      case STORYBOARD_OVERLAY -> "Align reference frames with a scene";
      case LAYERED_IMAGES -> "Combine character sprites, expressions and layers";
      case IMAGE_ATTRIBUTES -> "Preview attributes and save profiles";
      case IMAGE_TINT -> "Adjust lights, tint, shadows and color grading";
      case VERSION_CONTROL -> "Review Git changes and search commit history";
      case PUPPETEER_LAUNCHER -> "Animate a scene or reopen a timeline";
      case SCRIPT_EDITOR -> "Search scripts, includes and references";
    };
  }

  public EditorPanelPlacement defaultPlacement() {
    return defaultPlacement;
  }

  public boolean defaultVisibleInChooser() {
    return defaultVisibleInChooser;
  }

  public String iconStyleClass() {
    return iconStyleClass;
  }

  /** Returns the file name of the panel's picture, or {@code null} if it has none. */
  public String iconAssetName() {
    return iconAssetName;
  }

  public String version() {
    return version;
  }

  public Maturity maturity() {
    return maturity;
  }

  /**
   * Returns the version for the list of panels, with a sign for how finished it is, such as {@code v1.0} or
   * {@code β0.8}.
   */
  public String versionBadge() {
    return maturity.prefix + version;
  }

  /** Returns the style class of the version. */
  public String versionStyleClass() {
    return maturity.styleClass;
  }

  /** Returns the name, version and state of the panel for a tooltip. */
  public String versionTooltip() {
    return displayName + " " + versionBadge() + " (" + maturity.displayName + ")";
  }

  /** Returns whether Editor Settings offers options for the panel. */
  public boolean editableInSettings() {
    return this != SCRIPT_EDITOR;
  }

  /** Returns whether the panel can be docked in a sidebar. */
  public boolean supportsDocking() {
    return this != SCRIPT_EDITOR && this != LAYERED_IMAGES;
  }

  /** Returns a new map with the places that panels have until the user changes them. */
  public static Map<EditorSidebarPanel, EditorPanelPlacement> defaultPlacements() {
    Map<EditorSidebarPanel, EditorPanelPlacement> placements =
        new EnumMap<>(EditorSidebarPanel.class);
    for (EditorSidebarPanel panel : values()) {
      placements.put(panel, panel.defaultPlacement);
    }
    return placements;
  }

  /** Returns a new map that tells which panels are offered until the user changes it. */
  public static Map<EditorSidebarPanel, Boolean> defaultChooserVisibility() {
    Map<EditorSidebarPanel, Boolean> visibility =
        new EnumMap<>(EditorSidebarPanel.class);
    for (EditorSidebarPanel panel : values()) {
      visibility.put(panel, panel.defaultVisibleInChooser);
    }
    return visibility;
  }

  /** Returns the panel with a name from the preferences file, in any case, or {@code null}. */
  public static EditorSidebarPanel fromKey(String key) {
    if (key == null || key.isBlank()) return null;
    for (EditorSidebarPanel panel : values()) {
      if (panel.key.equalsIgnoreCase(key.trim())) return panel;
    }
    return null;
  }

  /** How finished a panel is. */
  public enum Maturity {
    STABLE("v", "Stable", "panel-chooser-version-stable"),
    BETA("β", "Beta", "panel-chooser-version-beta"),
    ALPHA("α", "Alpha", "panel-chooser-version-alpha");

    private final String prefix;
    private final String displayName;
    private final String styleClass;

    /**
     * Describes a state.
     *
     * @param prefix sign before the version
     * @param displayName name shown to the user
     * @param styleClass style class of the version
     */
    Maturity(String prefix, String displayName, String styleClass) {
      this.prefix = prefix;
      this.displayName = displayName;
      this.styleClass = styleClass;
    }
  }
}
