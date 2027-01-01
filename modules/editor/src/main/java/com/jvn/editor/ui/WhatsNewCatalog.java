package com.jvn.editor.ui;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Versioned release notes shown by the editor after an application update.
 *
 * <p>Each shipped version should add a curated entry here. The display decision deliberately uses
 * the full version label, so moving from an alpha to a beta or stable build is treated as a version
 * change even when the numeric version is unchanged.
 */
public final class WhatsNewCatalog {
  private static final Map<String, Release> RELEASES = createReleases();

  private WhatsNewCatalog() {
  }

  public static boolean shouldShow(String currentVersion, String lastSeenVersion) {
    String current = clean(currentVersion);
    if (current.isBlank()) return false;
    return !current.equalsIgnoreCase(clean(lastSeenVersion));
  }

  public static Release forVersion(String versionLabel) {
    String displayVersion = clean(versionLabel);
    if (displayVersion.isBlank()) displayVersion = "Current version";

    Release exact = RELEASES.get(key(displayVersion));
    if (exact != null) return exact.withVersionLabel(displayVersion);

    Release base = RELEASES.get(key(baseVersion(displayVersion)));
    if (base != null) return base.withVersionLabel(displayVersion);

    return new Release(
        displayVersion,
        "A new version of JVN is ready.",
        List.of(new Section(
            "This release",
            "This build does not include a detailed release-note entry.",
            List.of(
                "Your projects and editor preferences remain available.",
                "You can reopen this screen at any time from Help > What's New."))),
        false);
  }

  private static Map<String, Release> createReleases() {
    Map<String, Release> releases = new LinkedHashMap<>();
    add(releases, new Release(
        "v0.13.0", "Follow a story branch, test its choices and replay it after edits.",
        List.of(
            new Section("VNS debugger", "Run to cursor follows the story from the beginning.", List.of(
                "Choose a path at each menu. At a breakpoint, use Edit variable to try a new value.",
                "Record route, make your choices and press Stop. Replay checks each choice against the edited script.")),
            new Section("Test routes", "Explore available choices in the current preview script.", List.of(
                "Check the report for broken jumps, possible loops and endings the test did not reach.")),
            new Section("Story Map", "Follow the current preview on the canvas.", List.of(
                "Amber marks the current arc. Green marks visited arcs and confirmed transitions."))),
        true));
    add(releases, new Release(
        "v0.12.0", "Verify the game you share and keep your place while editing.",
        List.of(
            new Section("Build & Publish", "Export one game with its matching checksum.", List.of(
                "Select your build in Artifacts and choose Export verified package…",
                "Choose an empty folder. If the checksum no longer matches, rebuild before sharing.")),
            new Section("Recovery", "Keep earlier versions of scripts, drafts and game saves.", List.of(
                "Review external changes before saving. Puppeteer keeps competing drafts separate.",
                "The desktop Load menu can restore a damaged game save from its previous copy.")),
            new Section("VNS debugger", "Click a line number or press F9 to toggle a breakpoint.", List.of(
                "Breakpoints move with your edits. Hot reload tries to resume at the same dialogue."))),
        true));
    add(releases, new Release(
        "v0.11.0", "Open the installed Editor and preview visual novels offline.",
        List.of(
            new Section("Desktop launch", "The Hub includes the Editor and Runtime.", List.of(
                "Start a VN preview offline. Exporting a game may still need a connection.",
                "Restart the Hub to repair a damaged desktop payload.")),
            new Section("Recover your work", "Review unsaved edits before restoring them.", List.of(
                "Choose Open Recovery Draft in the File menu and use Save As to restore a copy.",
                "Older JSON saves keep a backup during migration. Newer save schemas are protected."))),
        true));
    add(releases, new Release(
        "v0.10.1", "The editor’s sidebar tools share a common header and adapt to narrow docks.",
        List.of(new Section("Sidebar tools", "Look for Help at the right edge of the tool heading.", List.of(
            "Panel titles wrap when space is tight. Both editor themes use the same heading layout.",
            "Assets, Diagnostics, Story Map and Layout Editors stack filter controls when the dock narrows.",
            "Press Esc in a filter to clear it. Diagnostics also resets its category and severity filters."),
            AeroIcon.Kind.INSPECTOR, null)), true));
    add(releases, new Release(
        "v0.10.0", "Learn at your own pace and test the game you ship.",
        List.of(
            new Section("Ginger’s tutorial", "Create a Tutorial project to explore 76 lessons in 32 groups.", List.of(
                "Each lesson opens with a question. Work through it with Ginger, try the example, or leave it for later.",
                "The watercolor dock uses Java2D. The Java lessons show how its painter connects to VNS and keyboard input.",
                "Search the map for a lesson or open Engine reference to read the bundled manual."),
                AeroIcon.Kind.DOCUMENTATION, null),
            new Section("Build & Publish", "Inspect the package your players will receive.", List.of(
                "The Build view reports the Gradle exit result and refreshes the artifact list after a build.",
                "The desktop smoke tests extract each package and run its game launcher on the target host."),
                AeroIcon.Kind.BUILD, "build-workspace.jpg")), true));
    add(releases, new Release(
        "v0.9.7", "Explore Ginger’s tutorial through the in-game topic map.",
        List.of(new Section("Tutorial topic map", "Pan or search the map after Ginger’s introduction.", List.of(
            "Choose from 52 lessons and return to the map between topics.",
            "Scroll up during dialogue to roll back when enabled in Settings."),
            AeroIcon.Kind.DOCUMENTATION, null)), true));
    add(releases, new Release(
        "v0.9.6", "Ginger's tutorial has a watercolor title screen and looping music.",
        List.of(new Section("Tutorial menus", "Settings, Save, and Load slide in over the background.", List.of(
            "The title screen visualizer responds to the lo-fi track.",
            "The same music keeps playing through the lessons and save loads."),
            AeroIcon.Kind.NEW_PROJECT, null)), true));
    add(releases, new Release(
        "v0.9.5", "A repaired tutorial title screen and more examples with Ginger.",
        List.of(
            new Section("Tutorial title screen", "The title and menu buttons have separate space on screen.", List.of(
                "The updated runtime also corrects the default layout in older wizard-generated tutorials."),
                AeroIcon.Kind.NEW_PROJECT, null),
            new Section("Read the script as it runs", "Ginger introduces the tutorial with a line you can edit.", List.of(
                "Follow live source excerpts for choices, movement, backgrounds, lighting, and more.",
                "Create a new Tutorial project to get the updated lessons."),
                AeroIcon.Kind.DOCUMENTATION, null)), true));
    add(releases, new Release(
        "v0.9.4", "Build menus visually and work on scripts with better editing tools.",
        List.of(
            new Section("Layout Studio", "Build and preview menus using the runtime renderer.", List.of(
                "Drag menu items, dialogue boxes, and choices on the canvas.",
                "Switch between Design and Source with one undo history."),
                AeroIcon.Kind.LAYOUT, null),
            new Section("Script editing", "VNS and JES have richer highlighting and completion.", List.of(
                "Use the Aero minimap to see the full script and jump between sections.",
                "The wiki highlights VNS, JES, layout properties, and other code examples."),
                AeroIcon.Kind.SCRIPT_EDITOR, null),
            new Section("New game workspace", "Choose Writing Project, Tutorial, or Blank Sandbox.", List.of(
                "Tutorial includes 30 focused lessons with code examples.",
                "Configure the project, viewport, and starter files in the wizard."),
                AeroIcon.Kind.NEW_PROJECT, null)), true));
    add(releases, new Release(
        "v0.9.3", "Meet Ginger in the tutorial workspace.",
        List.of(
            new Section("Ginger’s studio", "Choose Tutorial in New Project, then select Start tutorial.", List.of(
                "Explore 30 lessons. Follow either branch in the envelope example and return to your topic list.",
                "Use the arrows and Enter to choose a route. Progress follows you between lessons."),
                AeroIcon.Kind.DOCUMENTATION, null),
            new Section("In-game menus", "Pause, Settings, Save and Load share the tutorial’s illustrated menu design.", List.of(
                "Adjust settings with sliders and switches. Browse saved games with inline thumbnails."),
                AeroIcon.Kind.PROJECT, null)), true));
    add(releases, new Release(
        "v0.9.2", "Create a playable project with Pip from New Project.",
        List.of(
            new Section("Tutorial Workspace with Pip", "Choose Tutorial Workspace with Pip, then Create Pip Tutorial.", List.of(
                "Run the project and choose Start tutorial. Pip opens the topic menu for all 30 lessons.",
                "Older projects keep their own scripts. Create a fresh tutorial workspace to get the current course."),
                AeroIcon.Kind.DOCUMENTATION, null),
            new Section("Editor colors", "Run and Build & Publish now use the active Editor palette.", List.of(
                "Both windows share the Editor’s background, toolbar gradients, borders and selection colors."),
                AeroIcon.Kind.BUILD, null)), true));
    add(releases, new Release(
        "v0.9.1", "A new Build & Publish workspace and fixes for launching the current Editor and tutorial.",
        List.of(
            new Section("Build & Publish", "Choose a package format, set your target and ship from the same window.", List.of(
                "Package, Checks, Release and Artifacts each have a page in the sidebar. Your selected build and Ship action stay in view.",
                "Open Runtime and archive options for advanced settings. Native installer options appear when you choose that format."),
                AeroIcon.Kind.BUILD, "build-workspace.jpg"),
            new Section("Run workspace", "Use Run to open JVN Run Workspace and follow the current playtest.", List.of(
                "Search the output, stop or reload the game, and inspect frame timing and image caches.",
                "The source launcher refreshes its compiled classpath when the engine version, checkout or revision changes."),
                AeroIcon.Kind.RUN, "run-workspace.jpg"),
            new Section("Tutorial Workspace", "Create a new Tutorial Workspace to open Pip’s monochrome topic menu.", List.of(
                "The New Game window installs the guided course and points the game manifest to its topic menu.",
                "The 30 topics can be opened independently. Progress records a topic once, including when it is replayed."),
                AeroIcon.Kind.DOCUMENTATION, null)), true));
    add(releases, new Release(
        "v0.9.0",
        "A new Run workspace, scene lighting tools, and desktop installers.",
        List.of(
            new Section("Run workspace", "Follow a playtest from launch through the final frame.", List.of(
                "The session sidebar keeps the launch target, elapsed time, CPU, heap and frame rate beside your output.",
                "Use Hot reload to apply saved game changes. Open Render inspector to see frame timing, cache hits and misses, and resident assets."),
                AeroIcon.Kind.RUN, "run-workspace.jpg"),
            new Section("Scene lighting", "Edit the light rig against your scene and compare the result before applying it.", List.of(
                "Select a light in the outliner, adjust it in the inspector, or nudge it from the keyboard.",
                "Split comparison shows the grade beside the original. Graded backgrounds stay visible during Puppeteer playback."),
                AeroIcon.Kind.LIGHTING, "lighting-studio.jpg"),
            new Section("Story Map", "Play a route directly from its entry label.", List.of(
                "Right-click an arc and choose Run from Entry. Open Script takes you to its source.",
                "Use Connections to follow incoming and outgoing routes, or search and press Enter to focus a matching arc."),
                AeroIcon.Kind.STORY_MAP, null),
            new Section("Build and Git", "Prepare a game package and review project changes inside the Editor.", List.of(
                "Choose packaging options and run the project checks from Build & Publish.",
                "Version Control keeps project changes and repository actions together. New projects can initialize a repository with an initial commit."),
                AeroIcon.Kind.BUILD, null),
            new Section("Guided tutorial", "Start a Tutorial Workspace to learn with Pip.", List.of(
                "Choose a topic from the monochrome lesson menu. Lessons can be opened independently.",
                "Try character movement, camera staging and lighting in the example scenes."),
                AeroIcon.Kind.DOCUMENTATION, null),
            new Section("Desktop installers", "Install the Engine Hub and open its bundled Editor workspace.", List.of(
                "Run the Windows x64 installer or drag the app from the Apple Silicon disk image into Applications. Linux x64 has a portable archive.",
                "Each download includes JDK 21. The first Editor build fetches its Gradle dependencies."),
                AeroIcon.Kind.PROJECT, null)), true));
    add(releases, new Release(
        "v0.8.0",
        "More reliable project editing, asset loading, saves, and live reload.",
        List.of(
            new Section("Project editing", "Keep your work intact while navigating and creating files.", List.of(
                "Workspace indexing handles relative project paths and folder-link cycles.",
                "New files preserve existing content; rename actions reject directory paths.",
                "File creation cannot follow existing folder links outside the project.")),
            new Section("Assets and persistence", "More predictable loading and storage.", List.of(
                "Asset packs use ZIP directory lookup and streaming reads instead of repeated full scans.",
                "Image-cache memory accounting remains accurate when values change or budgets are very large.",
                "Saves, settings, and persistent progress use independent temporary files before replacement.",
                "Invalid non-finite audio volumes are ignored and save lists exclude directories.")),
            new Section("Live reload and plugins", "More dependable connections and compatibility checks.", List.of(
                "Hot reload listens only on localhost, bounds client work, and closes connections on shutdown.",
                "Invalid ports and oversized commands are handled without crashing the editor or runtime.",
                "Plugin caret ranges respect compatibility boundaries for versions below 1.0."))),
        true));
    add(releases, new Release(
        "v0.7.0",
        "License acceptance, Settings credits, and release checks in version 0.7.0.",
        List.of(new Section("Release integrity", "A stronger final check before games ship.", List.of(
            "Version 0.7.0 required acceptance of its license and terms. MPL 2.0 builds make receipts optional.",
            "Runtime settings show Made with JVN and the actual engine version using the official SVG logo.",
            "Final package verification checks engine jars, branding, notices, and checksums before release or publishing."))),
        true));
    add(releases, new Release(
        "v0.5.0",
        "Smarter asset labeling, smoother layered animation, and better tools for tuning and verifying your project.",
        List.of(
            new Section(
                "Automatic character and asset labels",
                "Turn project assets into script-ready declarations with names that fit your project.",
                List.of(
                    "The auto-labeling dashboard follows existing declarations and sibling naming patterns when suggesting character and asset labels.",
                    "Existing aliases are respected, and missing files or conflicting labels are reported before declarations are generated.",
                    "Quoted asset paths support filenames with spaces, and repeated generation avoids duplicate declarations.")),
            new Section(
                "Smoother layered animation",
                "Head and body animations spend less time rebuilding unchanged character metadata.",
                List.of(
                    "Layer target names and group metadata are reused across frames while movement, visibility, and expression changes remain live.",
                    "A measured Was I Write scene replay reduced median frame work from 21.4 ms to 7.3 ms on the test Mac, with identical final rendered pixels. Results vary by project and hardware.",
                    "Active transformed sprite layers stay resident to avoid repeated image loading during playback.")),
            new Section(
                "Engine Hub rendering and tools",
                "Choose a preview budget, inspect the actual renderer, and record performance from the Hub.",
                List.of(
                    "GPU Preferred uses supported Windows, macOS, and Linux backends with software fallback and normal driver qualification.",
                    "Preview frame budgets offer Automatic, 30, 60, and 120 FPS options to balance smoothness and rendering work.",
                    "Check Actual Renderer reports the initialized JavaFX backend.",
                    "Tools now includes Quick Verification, Prepare Editor Launch, JFR session recording, the recordings folder, and a copyable performance setup.")),
            new Section(
                "Editor polish and reliability",
                "Clearer authoring tools and more dependable previews.",
                List.of(
                    "Refreshed editor and sidebar icons make common actions easier to distinguish.",
                    "Puppeteer launch reconstruction and scene layering more faithfully preserve authored character placement.",
                    "macOS Keychain handling is more stable, and the documentation website has been synchronized with the engine docs."))),
        true));
    add(releases, new Release(
        "v0.4.4.1",
        "A configurable Render Pipeline, smoother Puppeteer playback, and a more capable Engine Hub.",
        List.of(new Section(
            "Rendering and Engine Hub",
            "Manage GPU acceleration, renderer diagnostics, performance displays, UI scale, and Project Explorer icon themes from the Hub.",
            List.of())),
        true));
    add(releases, new Release(
        "v0.4.3.1",
        "VNS diagnostics now identify parse errors in included files instead of pointing at blank lines in the open script.",
        List.of(new Section(
            "VNS diagnostics",
            "Parse errors in included files now show their real source and line instead of pointing at blank lines in the open script.",
            List.of())),
        true));
    add(releases, new Release(
        "v0.4.3",
        "Broader runtime reach, stronger VNS authoring, and a more dependable play loop.",
        List.of(
            new Section(
                "Web and release workflows",
                "JVN projects are easier to launch and package beyond the desktop editor.",
                List.of(
                    "The web runtime now includes an executable browser bootstrap, application configuration parsing, and a complete runtime session.",
                    "Runtime packaging, project storage, and accessibility behavior are more resilient.",
                    "Console launches now provide a clearer, more consistent path from project actions into a running game.")),
            new Section(
                "VNS authoring tools",
                "The visual-novel workflow has gained faster controls and clearer feedback.",
                List.of(
                    "The VNS tool strip now uses distinct controls for preview, validation, formatting, navigation, and related actions.",
                    "the diagnostics utilities handle timeline issues more safely and offer clearer refresh and toolbar actions.",
                    "Preview launches keep their visible game window and no longer leave hidden preview audio playing.")),
            new Section(
                "Characters and dialogue",
                "Authors have more control over how speakers look and behave.",
                List.of(
                    "Dialogue speakers can define their own persistent colors.",
                    "Characters can keep an authored scale across VNS scenes, with matching editor preview support.",
                    "Expression transitions have been hardened so rapid changes settle on the intended pose.")),
            new Section(
                "Runtime stability and polish",
                "Core playback paths now behave more predictably under real project load.",
                List.of(
                    "Update loops, renderer primitives, audio ownership, and title-menu music startup are more robust.",
                    "The gameplay menu and dialogue presentation have moved closer to full runtime parity.",
                    "Performance HUD metrics now report frame timing and activity more accurately."))),
        true));
    add(releases, new Release(
        "v0.4.2",
        "A more immediate authoring loop, calmer runtime feedback, and sharper editor tools.",
        List.of(
            new Section(
                "Richer Puppeteer previews",
                "The canvas now communicates useful timeline state while you author.",
                List.of(
                    "See playback mode, precise time, selected target, and selected property directly in the preview.",
                    "Track the active expression, layered-expression count, and next keyframe or event at a glance.",
                    "Use the same live readout in compact and focused preview layouts without obscuring anchor placement.")),
            new Section(
                "Improved runtime feedback",
                "Startup and failure states are clearer without interrupting fast runs.",
                List.of(
                    "A themed loading card appears only when preparation takes long enough to notice, then fades after the first frame.",
                    "Runtime errors now emphasize source context, likely cause, recovery actions, and readable technical details.",
                    "Reload, continue, and copy-details shortcuts work from the error screen while gameplay input stays blocked.")),
            new Section(
                "Diagnostics and tool consistency",
                "Sidebar utilities now share a more coherent visual and interaction language.",
                List.of(
                    "VNS diagnostics handle malformed and incomplete source more gracefully and report a broader set of issues.",
                    "Diagnostic actions use clearer icons and more consistent control styling.",
                    "Sidebar tool buttons now follow the same dimensional JVN button treatment used by primary editor actions.")),
            new Section(
                "Version-aware release notes",
                "Update information now appears when it is relevant and remains easy to revisit.",
                List.of(
                    "A dedicated What's New screen opens once whenever the installed JVN version changes.",
                    "Launcher and Editor share the last-seen version, preventing the same release summary from opening twice.",
                    "The Engine Hub announcement bell and screen have been retired in favor of version-specific release notes."))),
        true));
    return Map.copyOf(releases);
  }

  private static void add(Map<String, Release> releases, Release release) {
    releases.put(key(release.versionLabel()), release);
  }

  private static String baseVersion(String versionLabel) {
    String clean = clean(versionLabel);
    int qualifier = clean.indexOf(' ');
    return qualifier < 0 ? clean : clean.substring(0, qualifier);
  }

  private static String key(String versionLabel) {
    return clean(versionLabel).toLowerCase(Locale.ROOT);
  }

  private static String clean(String value) {
    return value == null ? "" : value.trim();
  }

  public record Release(
      String versionLabel,
      String summary,
      List<Section> sections,
      boolean curated) {

    public Release {
      versionLabel = clean(versionLabel);
      summary = clean(summary);
      sections = sections == null ? List.of() : List.copyOf(sections);
    }

    private Release withVersionLabel(String displayVersion) {
      return new Release(displayVersion, summary, sections, curated);
    }
  }

  public record Section(String title, String summary, List<String> changes, AeroIcon.Kind icon, String preview) {
    public Section(String title, String summary, List<String> changes) {
      this(title, summary, changes, AeroIcon.Kind.DOCUMENTATION, null);
    }

    public Section {
      title = clean(title);
      summary = clean(summary);
      changes = changes == null
          ? List.of()
          : changes.stream().map(WhatsNewCatalog::clean).filter(text -> !text.isBlank()).toList();
    }
  }
}
