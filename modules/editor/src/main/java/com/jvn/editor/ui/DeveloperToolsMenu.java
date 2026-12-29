package com.jvn.editor.ui;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.Window;

/** The DevTools menu of the editor and launcher, and the options that it stores. */
public final class DeveloperToolsMenu {
  private static final String KEY_EDITOR_MAX_HEAP_MB = "editor.jvm.maxHeapMb";
  private static final String KEY_CAPTURE_EDITOR_OUTPUT = "launcher.captureEditorOutput";
  private static final String KEY_AUTO_WRITE_EDITOR_DIAGNOSTICS = "editor.autoWriteDiagnostics";
  private static final int MIN_HEAP_MB = 256;
  private static final int MAX_HEAP_MB = 65536;

  private DeveloperToolsMenu() {}

  /** Creates a menu whose diagnostics bundle has no files of a project. */
  public static Menu create(String appName,
                            Supplier<Window> ownerSupplier,
                            Runnable refreshLogs) {
    return create(appName, ownerSupplier, refreshLogs, List::of);
  }

  /** Creates a menu without the option to write editor diagnostics automatically. */
  public static Menu create(String appName,
                            Supplier<Window> ownerSupplier,
                            Runnable refreshLogs,
                            Supplier<List<Path>> contextRootsSupplier) {
    return create(appName, ownerSupplier, refreshLogs, contextRootsSupplier, false);
  }

  /**
   * Creates the menu.
   *
   * @param appName the program's name in runtime details and diagnostics
   * @param ownerSupplier gives the window that dialogs belong to
   * @param refreshLogs updates the logs panel, or {@code null} if there is none
   * @param contextRootsSupplier gives the folders to search for files for a diagnostics bundle
   * @param includeEditorDiagnosticHeartbeat whether to offer writing editor diagnostics automatically
   */
  public static Menu create(String appName,
                            Supplier<Window> ownerSupplier,
                            Runnable refreshLogs,
                            Supplier<List<Path>> contextRootsSupplier,
                            boolean includeEditorDiagnosticHeartbeat) {
    Menu menu = new Menu("DevTools");

    MenuItem miRuntimeInfo = new MenuItem("Show Runtime Info");
    miRuntimeInfo.setOnAction(e -> showRuntimeInfo(owner(ownerSupplier), appName));

    MenuItem miCopyRuntimeInfo = new MenuItem("Copy Runtime Info");
    miCopyRuntimeInfo.setOnAction(e -> copyRuntimeInfo(appName));

    MenuItem miGc = new MenuItem("Run GC");
    miGc.setOnAction(e -> {
      System.gc();
      EditorDialogs.info(owner(ownerSupplier), "DevTools", "Requested a JVM garbage collection pass.");
    });

    MenuItem miRefreshLogs = new MenuItem("Refresh Logs Panel");
    miRefreshLogs.setGraphic(RefreshIcon.of(16));
    miRefreshLogs.setOnAction(e -> {
      if (refreshLogs != null) refreshLogs.run();
    });
    miRefreshLogs.setDisable(refreshLogs == null);

    MenuItem miSaveLogs = new MenuItem("Save Diagnostics Bundle...");
    miSaveLogs.setOnAction(e -> DeveloperDiagnosticsExporter.chooseAndExport(
        owner(ownerSupplier),
        appName,
        contextRootsSupplier));

    MenuItem miHeap = new MenuItem("Editor JVM Memory...");
    miHeap.setOnAction(e -> configureEditorHeap(owner(ownerSupplier)));

    CheckMenuItem miCaptureEditorOutput = new CheckMenuItem("Capture Editor Process Output");
    miCaptureEditorOutput.setSelected(isCaptureEditorProcessOutputEnabled());
    miCaptureEditorOutput.setOnAction(e -> {
      if (!save(owner(ownerSupplier), KEY_CAPTURE_EDITOR_OUTPUT, Boolean.toString(miCaptureEditorOutput.isSelected()))) {
        miCaptureEditorOutput.setSelected(isCaptureEditorProcessOutputEnabled());
        return;
      }
      EditorDialogs.info(
          owner(ownerSupplier),
          "DevTools",
          "Editor process output capture is "
              + (miCaptureEditorOutput.isSelected() ? "enabled." : "disabled."));
    });

    CheckMenuItem miAutoWriteDiagnostics = new CheckMenuItem("Auto-write Editor Diagnostics");
    miAutoWriteDiagnostics.setSelected(isAutoWriteEditorDiagnosticsEnabled());
    miAutoWriteDiagnostics.setOnAction(e -> {
      if (!save(owner(ownerSupplier), KEY_AUTO_WRITE_EDITOR_DIAGNOSTICS,
          Boolean.toString(miAutoWriteDiagnostics.isSelected()))) {
        miAutoWriteDiagnostics.setSelected(isAutoWriteEditorDiagnosticsEnabled());
        return;
      }
      EditorDialogs.info(
          owner(ownerSupplier),
          "DevTools",
          "Editor diagnostics heartbeat auto-write is "
              + (miAutoWriteDiagnostics.isSelected() ? "enabled." : "disabled."));
    });

    MenuItem miOpenSettings = new MenuItem("Open DevTools Settings File");
    miOpenSettings.setOnAction(e -> openSettingsFile(owner(ownerSupplier)));

    List<MenuItem> items = new ArrayList<>(List.of(
        miRuntimeInfo,
        miCopyRuntimeInfo,
        miGc,
        new SeparatorMenuItem(),
        miRefreshLogs,
        miSaveLogs,
        new SeparatorMenuItem(),
        miHeap,
        miCaptureEditorOutput));
    if (includeEditorDiagnosticHeartbeat) {
      items.add(miAutoWriteDiagnostics);
    }
    items.add(miOpenSettings);
    menu.getItems().addAll(items);
    menu.setOnShowing(e -> {
      miCaptureEditorOutput.setSelected(isCaptureEditorProcessOutputEnabled());
      if (includeEditorDiagnosticHeartbeat) {
        miAutoWriteDiagnostics.setSelected(isAutoWriteEditorDiagnosticsEnabled());
      }
    });
    return menu;
  }

  /** Returns the JVM arguments for starting the editor: those set in the Hub, and the heap size set here. */
  public static List<String> configuredEditorJvmArgs() {
    List<String> managed = managedJvmArgs();
    Optional<Integer> heapMb = configuredEditorHeapMb();
    if (heapMb.isEmpty() || managed.stream().anyMatch(argument -> argument.startsWith("-Xmx"))) {
      return managed;
    }
    List<String> combined = new ArrayList<>(managed);
    combined.add("-Xmx" + heapMb.get() + "m");
    return List.copyOf(combined);
  }

  /**
   * Returns the JVM arguments that Engine Hub has written for new programs, one for each line of the file. If
   * the file is missing or can't be read, there are none.
   */
  private static List<String> managedJvmArgs() {
    Path file = Path.of(System.getProperty("user.home", "."), ".jvn", "jvm-launch.args");
    if (!Files.isRegularFile(file)) return List.of();
    try {
      return Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8).stream()
          .map(String::trim)
          .filter(line -> !line.isEmpty())
          .toList();
    } catch (IOException ignored) {
      return List.of();
    }
  }

  /** Returns whether the launcher records what an editor that it starts prints. */
  public static boolean isCaptureEditorProcessOutputEnabled() {
    return Boolean.parseBoolean(settings().get(KEY_CAPTURE_EDITOR_OUTPUT, "true"));
  }

  /** Returns whether the editor writes diagnostics by itself while it runs. */
  public static boolean isAutoWriteEditorDiagnosticsEnabled() {
    return Boolean.parseBoolean(settings().get(KEY_AUTO_WRITE_EDITOR_DIAGNOSTICS, "false"));
  }

  /** Returns the memory limit that the user has set, or nothing if it is missing or out of range. */
  private static Optional<Integer> configuredEditorHeapMb() {
    String raw = settings().get(KEY_EDITOR_MAX_HEAP_MB, "").trim();
    if (raw.isBlank()) return Optional.empty();
    try {
      int value = Integer.parseInt(raw);
      if (value < MIN_HEAP_MB || value > MAX_HEAP_MB) return Optional.empty();
      return Optional.of(value);
    } catch (NumberFormatException ignored) {
      return Optional.empty();
    }
  }

  /** Lets the user enter the memory limit for new editors. */
  private static void configureEditorHeap(Window owner) {
    String current = configuredEditorHeapMb().map(String::valueOf).orElse("");
    Optional<String> value = EditorDialogs.promptText(
        owner,
        "Editor JVM Memory",
        "Set the editor max heap for editor launches started from the launcher. Leave blank to use the JVM default. This applies on the next editor launch.",
        "Max heap in MB",
        current,
        "2048",
        "Save");
    if (value.isEmpty()) return;

    String raw = value.get() == null ? "" : value.get().trim();
    if (raw.isBlank()) {
      if (!save(owner, KEY_EDITOR_MAX_HEAP_MB, null)) return;
      EditorDialogs.info(owner, "Editor JVM Memory", "Editor launches will use the JVM default heap size.");
      return;
    }
    try {
      int mb = Integer.parseInt(raw);
      if (mb < MIN_HEAP_MB || mb > MAX_HEAP_MB) {
        EditorDialogs.warning(owner, "Editor JVM Memory", "Use a value between " + MIN_HEAP_MB + " and " + MAX_HEAP_MB + " MB.");
        return;
      }
      if (!save(owner, KEY_EDITOR_MAX_HEAP_MB, Integer.toString(mb))) return;
      EditorDialogs.info(owner, "Editor JVM Memory", "Editor launches will use -Xmx" + mb + "m on the next launch.");
    } catch (NumberFormatException ex) {
      EditorDialogs.warning(owner, "Editor JVM Memory", "Enter a whole number of megabytes, or leave the field blank.");
    }
  }

  /** Changes an option and tells the user if that failed. Returns whether it was saved. */
  private static boolean save(Window owner, String key, String value) {
    try {
      settings().set(key, value);
      return true;
    } catch (IOException ex) {
      EditorDialogs.error(owner, "DevTools Settings", "The option was not saved.", ex,
          "Check the settings file: " + settingsFile().toAbsolutePath());
      return false;
    }
  }

  private static void showRuntimeInfo(Window owner, String appName) {
    EditorDialogs.showTextBlock(owner, "DevTools Runtime Info", appName + " JVM/runtime details.", runtimeInfo(appName), "Close");
  }

  private static void copyRuntimeInfo(String appName) {
    ClipboardContent content = new ClipboardContent();
    content.putString(runtimeInfo(appName));
    Clipboard.getSystemClipboard().setContent(content);
  }

  /** Returns the versions, memory use and options of the running program as text. */
  private static String runtimeInfo(String appName) {
    Runtime runtime = Runtime.getRuntime();
    MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
    MemoryUsage heap = memoryBean.getHeapMemoryUsage();
    MemoryUsage nonHeap = memoryBean.getNonHeapMemoryUsage();
    List<String> lines = new ArrayList<>();
    lines.add("App: " + (appName == null || appName.isBlank() ? "JVN" : appName));
    lines.add("Java: " + System.getProperty("java.version", "unknown"));
    lines.add("Java home: " + System.getProperty("java.home", "unknown"));
    lines.add("OS: " + System.getProperty("os.name", "unknown") + " " + System.getProperty("os.version", ""));
    lines.add("User dir: " + System.getProperty("user.dir", ""));
    lines.add("Developer mode editor: " + System.getProperty("jvn.editor.developerMode", "false"));
    lines.add("Developer mode launcher: " + System.getProperty("jvn.launcher.developerMode", "false"));
    lines.add("Heap used/max: " + ByteSizes.megabytes(heap.getUsed()) + " / " + ByteSizes.megabytes(heap.getMax()));
    lines.add("Non-heap used: " + ByteSizes.megabytes(nonHeap.getUsed()));
    lines.add("Runtime max/free: " + ByteSizes.megabytes(runtime.maxMemory()) + " / " + ByteSizes.megabytes(runtime.freeMemory()));
    lines.add("Configured editor heap: " + configuredEditorHeapMb().map(v -> v + " MB").orElse("JVM default"));
    lines.add("Capture editor output: " + isCaptureEditorProcessOutputEnabled());
    lines.add("Auto-write editor diagnostics: " + isAutoWriteEditorDiagnosticsEnabled());
    lines.add("Input args: " + ManagementFactory.getRuntimeMXBean().getInputArguments());
    lines.add("DevTools settings: " + settingsFile().toAbsolutePath());
    return String.join("\n", lines);
  }

  /** Shows the options file in its folder and creates it first if necessary. */
  private static void openSettingsFile(Window owner) {
    try {
      Path file = settingsFile();
      settings().ensureExists();
      if (EditorPathExplorer.show(owner, file.toFile())) return;
      EditorDialogs.warning(
          owner,
          "DevTools Settings",
          "Could not reveal the DevTools settings file. Open it manually at: " + file.toAbsolutePath());
    } catch (Exception ex) {
      EditorDialogs.error(
          owner,
          "DevTools Settings",
          "Could not open the DevTools settings file.",
          ex,
          "Open it manually at: " + settingsFile().toAbsolutePath());
    }
  }

  /** Returns the options. They are read again each time, because editor and launcher share them. */
  private static DeveloperToolsSettings settings() {
    return new DeveloperToolsSettings(settingsFile());
  }

  private static Path settingsFile() {
    return Path.of(System.getProperty("user.home", "."), ".jvn-editor", "devtools.properties");
  }

  /** Returns the window from a supplier, or {@code null} if there is no supplier. */
  private static Window owner(Supplier<Window> ownerSupplier) {
    return ownerSupplier == null ? null : ownerSupplier.get();
  }
}
