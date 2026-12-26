package com.jvn.hub;

import static com.jvn.hub.HubActivityWidgets.*;
import static com.jvn.hub.HubButtons.*;
import static com.jvn.hub.HubInputs.*;
import static com.jvn.hub.HubMenus.*;
import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import com.jvn.artwork.CommandIcon;

import com.jvn.performance.PerformanceChart;
import com.jvn.performance.PerformanceChart.Metric;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.BorderFactory;
import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.ImageIcon;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.SpinnerNumberModel;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.plaf.basic.BasicCheckBoxUI;

/**
 * Standalone engine hub. a tiny Swing app that lets the user launch the editor,
 * launcher, or runtime, run common Gradle tasks, and pull-rebase the repository
 * without touching the {@code jvnw} wrapper CLI.
 *
 * <p>Shares the editor's Graphite Aero palette, with beveled chrome,
 * solid work surfaces, and a compact activity panel.</p>
 *
 * <p>Shells out to {@code ./gradlew} and {@code git}. The hub remains responsive while
 * a task runs; only one task at a time is allowed and the buttons disable for the
 * duration.</p>
 */
public final class JvnHub {

  private static final String PACKAGED_GRADLE_CACHE_MARKER_FILE = ".jvn-packaged-gradle-cache.properties";
  private static final String PUBLIC_DOCUMENTATION_URL = "https://javavectornexus.com";
  private static final String SOURCE_REPOSITORY_URL = "https://github.com/S1mplector/Java-Vector-Nexus";
  private static final int PROCESS_OUTPUT_PREFIX_LIMIT = 8192;
  private static final int MIN_HUB_HEIGHT = 540;
  private static final String PERFORMANCE_GRAPH_VISIBLE_KEY = "performance.graph.visible";
  private static final String PERFORMANCE_CHIPS_VISIBLE_KEY = "performance.chips.visible";
  private static final String TOOLTIPS_ENABLED_KEY = "tooltips.enabled";
  static {
    // Detects the display, which must happen before anything else in the Hub starts AWT.
    HubUiScale.currentUiScale();
  }

  private final Path projectRoot;
  private final EngineCheckout checkout;
  private final Path renderPipelinePreferencesFile;
  private final Path renderPipelineTuningFile;
  private final Path projectIconSettingsFile;
  private final Path jvmLaunchSettingsFile;
  private final Path jvmLaunchArgumentsFile;
  private final Path heapDumpDirectory;
  private final JFrame frame = new JFrame(HubApplicationIcon.NAME);
  private final JLabel statusLabel = new JLabel("Idle");
  private final JLabel footerBranchLabel = new JLabel("No branch");
  private final JLabel footerRootLabel = new JLabel();
  private final JLabel footerModeLabel = new JLabel("Standard");
  private final JLabel versionLabel = new JLabel();
  private final ActivitySpinner activitySpinner = new ActivitySpinner();
  private final JLabel activityTitle = new JLabel("Ready");
  private final JLabel activityDetail = new JLabel("Choose an action to get started.");
  private final StepListPanel activitySteps = new StepListPanel();
  private final ActivityProgressPanel activityPanel = new ActivityProgressPanel(new BorderLayout(ui(10), ui(8)));
  private final javax.swing.Timer spinnerTimer = new javax.swing.Timer(70, e -> activitySpinner.tick());
  private final CardLayout activityLayout = new CardLayout();
  private final JPanel activityViews = new JPanel(activityLayout);
  private final HubProcessHistory processHistory = new HubProcessHistory();
  private boolean showingProcessHistory;
  private final List<AbstractButton> actionButtons = new ArrayList<>();
  private final AtomicReference<Process> runningProcess = new AtomicReference<>();
  private final AtomicReference<UpdateProgressDialog> updateProgressDialog = new AtomicReference<>();
  private final AtomicReference<EngineUpdateReport.UpdateAttempt> activeUpdateAttempt = new AtomicReference<>();
  private final AtomicReference<HubPerformancePanel> performancePanel = new AtomicReference<>();
  private final RenderGraphCapture renderGraphCapture = new RenderGraphCapture();
  private final AtomicReference<JDialog> renderGraphViewer = new AtomicReference<>();
  private final AtomicBoolean updateCheckRunning = new AtomicBoolean(false);
  private int lastKnownIncoming = -1;
  private int activeStepIndex = -1;
  private String activeStepLabel = "";
  private boolean performanceGraphVisible = HubUiState.loadUiBoolean(PERFORMANCE_GRAPH_VISIBLE_KEY, true);
  private boolean performanceChipsVisible = HubUiState.loadUiBoolean(PERFORMANCE_CHIPS_VISIBLE_KEY, true);
  private boolean tooltipsEnabled = HubUiState.loadUiBoolean(TOOLTIPS_ENABLED_KEY, true);

  /** Developer Mode exposes engineering-focused actions and launch flags. */
  private boolean developerModeEnabled = false;
  private DeveloperModeToggleButton developerModeButton;
  /** Safe Mode launch toggle; applies to editor-side processes launched from the hub. */
  private boolean safeModeEnabled = false;
  private SafeModeToggleButton safeModeButton;
  private JPanel actionGrid;
  private JButton runEditorButton;
  private JButton buildAllButton;
  private JButton runTestsButton;
  private JButton gradleOptionsButton;
  private JButton buildShortcutsButton;
  private boolean gradleStacktraceEnabled = true;
  private boolean gradleInfoLoggingEnabled = false;
  private boolean gradleDebugLoggingEnabled = false;
  private boolean gradleOfflineEnabled = false;
  private boolean gradleRefreshDependenciesEnabled = false;
  private boolean gradleNoBuildCacheEnabled = false;
  private boolean gradleNoDaemonEnabled = false;
  private String gradleExtraArgs = "";
  /** Rendering profile persisted for editor, preview, launcher, and game-runtime processes. */
  private RenderPipelineSettings.Mode renderPipelineMode;
  private RenderPipelineSettings.Options renderPipelineOptions;
  /** Project-tree icon profile shared with editor processes launched by the Hub. */
  private ProjectIconThemeSettings.Options projectIconOptions;
  /** Memory and GC policy applied to every Hub-managed JVN application process. */
  private JvmLaunchSettings jvmLaunchSettings;
  /** Header shortcut for a lightweight local environment report. */
  private HeaderIconButton diagnosticsButton;
  /** Header shortcut for version, source, install, and update details. */
  private HeaderIconButton aboutButton;
  /** Header shortcut that opens the public documentation website. */
  private HeaderIconButton documentationButton;
  /** Update button with a right-aligned incoming-commit badge. */
  private UpdateEngineButton updateEngineButton;
  private boolean frameConfigured;
  private boolean shutdownInProgress;
  private ResizeOverlay resizeOverlay;
  private javax.swing.Timer resizeOverlayTimer;

  private JvnHub(Path projectRoot) {
    this.projectRoot = projectRoot;
    this.checkout = new EngineCheckout(projectRoot);
    this.renderPipelinePreferencesFile = RenderPipelineSettings.defaultPreferencesFile();
    this.renderPipelineTuningFile = RenderPipelineSettings.defaultTuningFile();
    this.projectIconSettingsFile = ProjectIconThemeSettings.defaultFile();
    this.jvmLaunchSettingsFile = JvmLaunchSettings.defaultSettingsFile();
    this.jvmLaunchArgumentsFile = JvmLaunchSettings.defaultArgumentsFile();
    this.heapDumpDirectory = JvmLaunchSettings.defaultHeapDumpDirectory();
    this.renderPipelineMode = RenderPipelineSettings.load(renderPipelinePreferencesFile);
    this.renderPipelineOptions = RenderPipelineSettings.loadOptions(renderPipelineTuningFile);
    this.projectIconOptions = ProjectIconThemeSettings.load(projectIconSettingsFile);
    this.jvmLaunchSettings = JvmLaunchSettings.load(jvmLaunchSettingsFile);
    writeJvmLaunchArguments(jvmLaunchSettings, false);
    configureToolTipManager(tooltipsEnabled);
    buildUi();
    checkIncomingUpdates(true);
  }

  /** Entry point. Can be invoked directly or via the {@code :hub:run} Gradle task. */
  public static void main(String[] args) {
    Path root = resolveProjectRoot(args);
    boolean openJvmMemorySettings = hasArgument(args, "--jvm-memory-settings");
    // Keep the cross-platform (Metal) L&F — Aqua on macOS tints custom backgrounds
    // with system chrome we cannot override per-component. Cross-platform L&F honors
    // setBackground/setForeground verbatim, which is what the custom theme needs.
    applyHubDefaults();
    SwingUtilities.invokeLater(() -> {
      HubApplicationIcon.installTaskbarIcon();
      HubLifecycleSplash splash = HubLifecycleSplash.startup();
      splash.showCentered();
      javax.swing.Timer launchDelay = new javax.swing.Timer(120, event -> {
        ((javax.swing.Timer) event.getSource()).stop();
        JvnHub hub = new JvnHub(root);
        hub.frame.setVisible(true);
        signalRelaunchReady();
        splash.closeAfter(320, null);
        if (openJvmMemorySettings) {
          SwingUtilities.invokeLater(hub::showJvmMemorySettingsDialog);
        }
      });
      launchDelay.setRepeats(false);
      launchDelay.start();
    });
  }

  /** Seed UIManager so ancillary components (tooltips, split panes, dialogs) match. */
  private static void applyHubDefaults() {
    UIManager.put("control", BG);
    UIManager.put("info", BG);
    UIManager.put("nimbusBase", BG);
    UIManager.put("nimbusBlueGrey", BORDER_NEUTRAL);
    // Root chrome that can otherwise bleed through as the cross-platform L&F's
    // default light grey behind the content pane and at the window edges.
    UIManager.put("Frame.background", BG);
    UIManager.put("Window.background", BG);
    UIManager.put("RootPane.background", BG);
    UIManager.put("Dialog.background", BG);
    HubAeroControls.installDefaults();
    UIManager.put("Panel.background", BG);
    UIManager.put("OptionPane.background", BG);
    UIManager.put("OptionPane.informationIcon", uiIcon(CommandIcon.Kind.ABOUT, 32));
    UIManager.put("OptionPane.questionIcon", uiIcon(CommandIcon.Kind.HELP, 32));
    UIManager.put("OptionPane.warningIcon", uiIcon(CommandIcon.Kind.WARNING, 32));
    UIManager.put("OptionPane.errorIcon", uiIcon(CommandIcon.Kind.ERROR, 32));
    UIManager.put("ToolTip.background", BG);
    UIManager.put("ToolTip.foreground", TEXT_SOFT);
    UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER_NEUTRAL));
    ToolTipManager.sharedInstance().setInitialDelay(280);
    ToolTipManager.sharedInstance().setReshowDelay(80);
    ToolTipManager.sharedInstance().setDismissDelay(12000);
    // macOS's native delegates paint a light menu strip regardless of component
    // background values. Basic delegates respect the Hub palette on every host.
    UIManager.put("MenuBarUI", "javax.swing.plaf.basic.BasicMenuBarUI");
    UIManager.put("MenuUI", "javax.swing.plaf.basic.BasicMenuUI");
    UIManager.put("MenuItemUI", "javax.swing.plaf.basic.BasicMenuItemUI");
    UIManager.put("CheckBoxUI", "javax.swing.plaf.basic.BasicCheckBoxUI");
    UIManager.put("ComboBoxUI", "javax.swing.plaf.basic.BasicComboBoxUI");
    UIManager.put("CheckBoxMenuItemUI", "javax.swing.plaf.basic.BasicCheckBoxMenuItemUI");
    UIManager.put("RadioButtonMenuItemUI", "javax.swing.plaf.basic.BasicRadioButtonMenuItemUI");
    UIManager.put("PopupMenuUI", "javax.swing.plaf.basic.BasicPopupMenuUI");
    UIManager.put("PopupMenuSeparatorUI", "javax.swing.plaf.basic.BasicPopupMenuSeparatorUI");
    UIManager.put("MenuBar.background", BG_TOP);
    UIManager.put("MenuBar.foreground", TEXT_PRIMARY);
    UIManager.put("Menu.background", BG_TOP);
    UIManager.put("Menu.foreground", TEXT_PRIMARY);
    UIManager.put("Menu.selectionBackground", SELECTION_BG);
    UIManager.put("Menu.selectionForeground", TEXT_PRIMARY);
    UIManager.put("Menu.arrowIcon", uiIcon(CommandIcon.Kind.ARROW_RIGHT, 12));
    UIManager.put("MenuItem.background", PANEL_BG);
    UIManager.put("MenuItem.foreground", TEXT_PRIMARY);
    UIManager.put("MenuItem.selectionBackground", SELECTION_BG);
    UIManager.put("MenuItem.selectionForeground", TEXT_PRIMARY);
    UIManager.put("MenuItem.acceleratorForeground", TEXT_SOFT);
    UIManager.put("MenuItem.acceleratorSelectionForeground", TEXT_PRIMARY);
    UIManager.put("CheckBoxMenuItem.background", PANEL_BG);
    UIManager.put("CheckBoxMenuItem.foreground", TEXT_PRIMARY);
    UIManager.put("CheckBoxMenuItem.selectionBackground", SELECTION_BG);
    UIManager.put("CheckBoxMenuItem.selectionForeground", TEXT_PRIMARY);
    UIManager.put("CheckBoxMenuItem.checkIcon", CommandIcon.selection(false, ui(15)));
    UIManager.put("RadioButtonMenuItem.background", PANEL_BG);
    UIManager.put("RadioButtonMenuItem.foreground", TEXT_PRIMARY);
    UIManager.put("RadioButtonMenuItem.selectionBackground", SELECTION_BG);
    UIManager.put("RadioButtonMenuItem.selectionForeground", TEXT_PRIMARY);
    UIManager.put("RadioButtonMenuItem.checkIcon", CommandIcon.selection(true, ui(15)));
    UIManager.put("CheckBox.background", PANEL_BG);
    UIManager.put("CheckBox.foreground", TEXT_SOFT);
    UIManager.put("ComboBox.background", BG);
    UIManager.put("ComboBox.foreground", TEXT_PRIMARY);
    UIManager.put("ComboBox.selectionBackground", HOVER_BG);
    UIManager.put("ComboBox.selectionForeground", TEXT_PRIMARY);
    UIManager.put("PopupMenu.background", PANEL_BG);
    UIManager.put("PopupMenu.foreground", TEXT_PRIMARY);
    UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(BORDER_NEUTRAL));
    UIManager.put("Separator.background", PANEL_BG);
    UIManager.put("Separator.foreground", BORDER_NEUTRAL);
    UIManager.put("PopupMenuSeparator.background", PANEL_BG);
    UIManager.put("PopupMenuSeparator.foreground", BORDER_NEUTRAL);
    UIManager.put("ScrollPane.background", BG);
    UIManager.put("TextArea.background", BG);
    UIManager.put("TextArea.foreground", LOG_TEXT);
    UIManager.put("TextArea.caretForeground", LOG_TEXT);
    UIManager.put("ScrollBar.background", BG);
    UIManager.put("ScrollBar.track", BG);
    scaleDefaultUiFonts();
  }

  private static void scaleDefaultUiFonts() {
    if (Math.abs(activeUiScale - 1.0) < 0.01) return;
    for (String key : List.of(
        "Button.font",
        "CheckBox.font",
        "Label.font",
        "Menu.font",
        "MenuItem.font",
        "OptionPane.buttonFont",
        "OptionPane.messageFont",
        "PopupMenu.font",
        "TextArea.font",
        "TextField.font",
        "ToggleButton.font",
        "ToolTip.font")) {
      Object value = UIManager.get(key);
      if (value instanceof Font font) {
        UIManager.put(key, font.deriveFont(uiFont(font.getSize2D())));
      }
    }
  }

  private void saveUiScale(String value) {
    Properties properties = HubUiState.loadUiState();
    properties.setProperty(UI_SCALE_KEY, value);
    writeUiState(properties);
  }

  private void savePerformanceVisibility() {
    Properties properties = HubUiState.loadUiState();
    properties.setProperty(PERFORMANCE_GRAPH_VISIBLE_KEY, Boolean.toString(performanceGraphVisible));
    properties.setProperty(PERFORMANCE_CHIPS_VISIBLE_KEY, Boolean.toString(performanceChipsVisible));
    writeUiState(properties);
  }

  private void saveTooltipVisibility() {
    Properties properties = HubUiState.loadUiState();
    properties.setProperty(TOOLTIPS_ENABLED_KEY, Boolean.toString(tooltipsEnabled));
    writeUiState(properties);
  }

  private void writeUiState(Properties properties) {
    Path file = HubUiState.uiStateFile();
    try {
      Files.createDirectories(file.getParent());
      try (var output = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
        properties.store(output, "JVN Engine Hub UI preferences. Auto-generated.");
      }
    } catch (IOException e) {
      appendLog("[hub] could not save UI preferences: " + e.getMessage());
    }
  }

  // --- UI assembly -----------------------------------------------------------

  private void buildUi() {
    if (!frameConfigured) {
      frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
      frame.addWindowListener(new WindowAdapter() {
        @Override public void windowClosing(WindowEvent e) { confirmAndExit(); }
      });
      frameConfigured = true;
    }

    JPanel root = new GradientPanel(new BorderLayout(0, ui(12)), BG_TOP, BG_BOTTOM);
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));

    root.add(buildHeader(), BorderLayout.NORTH);
    root.add(buildCenter(), BorderLayout.CENTER);
    root.add(buildFooter(), BorderLayout.SOUTH);

    frame.setContentPane(root);
    frame.setJMenuBar(buildMenuBar());
    // Keep the host frame aligned with the custom chrome.
    frame.setBackground(BG);
    frame.getRootPane().setBackground(BG);
    frame.getRootPane().setOpaque(true);
    frame.getContentPane().setBackground(BG);
    installResizeOverlay();
    HubApplicationIcon.applyTo(frame);

    Dimension hubSize = hubSizeForScale(activeUiScale);
    frame.setResizable(true);
    frame.setMinimumSize(uiDimension(BASE_HUB_WIDTH, MIN_HUB_HEIGHT));
    frame.setPreferredSize(hubSize);
    frame.pack();
    frame.setSize(hubSize);
    frame.setLocationRelativeTo(null);
  }

  private void installResizeOverlay() {
    resizeOverlay = new ResizeOverlay(frame);
    resizeOverlayTimer = new javax.swing.Timer(520, event -> resizeOverlay.setVisible(false));
    resizeOverlayTimer.setRepeats(false);
    frame.setGlassPane(resizeOverlay);
    frame.addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent event) {
        if (!frame.isShowing() || shutdownInProgress) return;
        resizeOverlay.updateDimensions();
        resizeOverlay.setVisible(true);
        resizeOverlayTimer.restart();
      }
    });
  }

  private JMenuBar buildMenuBar() {
    JMenuBar bar = new JMenuBar() {
      @Override
      protected void paintComponent(Graphics graphics) {
        Graphics2D chrome = (Graphics2D) graphics.create();
        chrome.setPaint(chromePaint(getHeight(), PANEL_BG_TOP, BG_TOP));
        chrome.fillRect(0, 0, getWidth(), getHeight());
        chrome.dispose();
      }
    };
    bar.setOpaque(true);
    bar.setBackground(BG_TOP);
    bar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_NEUTRAL));

    boolean busy = runningProcess.get() != null;
    String branch = EngineCheckout.resolveBranch(projectRoot);
    String version = HubVersion.displayVersionLabel(readDiskVersion());
    String updateSummary = lastKnownIncoming > 0
        ? lastKnownIncoming + " incoming commit" + (lastKnownIncoming == 1 ? "" : "s")
        : lastKnownIncoming == 0 ? "Up to date with " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF : "Update status unavailable";

    JMenu file = hubMenu("File", TEXT_SOFT, KeyEvent.VK_F);
    file.add(menuStatusCard("Engine workspace", compactMenuPath(projectRoot), TEXT_SOFT));
    file.addSeparator();
    file.add(hubMenuItem(
        "Show Engine Folder",
        "Reveal the active engine checkout in the system file manager.",
        CommandIcon.Kind.ABOUT,
        TEXT_SOFT,
        this::revealEngineRoot));
    file.add(hubMenuItem(
        "Show Hub Data Folder",
        "Open user-local JVN Hub state and configuration.",
        CommandIcon.Kind.OPTIONS,
        TEXT_SOFT,
        () -> revealHubFolder("data", Paths.get(System.getProperty("user.home", "."), ".jvn"))));
    file.add(hubMenuItem(
        "Show Hub Logs",
        "Open user-local Hub logs.",
        CommandIcon.Kind.DOCUMENTATION,
        TEXT_SOFT,
        () -> revealHubFolder("logs", Paths.get(System.getProperty("user.home", "."), ".jvn", "logs"))));
    file.add(hubMenuItem(
        "Copy Engine Path",
        "Copy the active engine root to the clipboard.",
        CommandIcon.Kind.CHECK,
        TEXT_SOFT,
        this::copyEngineRootPath));
    file.addSeparator();
    file.add(withAccelerator(hubMenuItem(
        "Quit Engine Hub",
        "Close the Hub after confirming any running task.",
        CommandIcon.Kind.CLOSE,
        TEXT_SOFT,
        this::confirmAndExit), KeyEvent.VK_Q, menuShortcutMask()));

    JMenu engine = hubMenu("Engine", ACCENT_NEUTRAL, KeyEvent.VK_E);
    engine.add(menuStatusCard(version + " · " + branch,
        HubVersion.isRunningFromSource() ? "Source checkout" : "Packaged engine workspace", ACCENT_NEUTRAL));
    engine.addSeparator();
    engine.add(hubMenuItem(
        "Module Inventory",
        "List every configured JVN module.",
        CommandIcon.Kind.ABOUT,
        ACCENT_NEUTRAL,
        this::showModuleInventory));
    engine.add(hubMenuItem(
        "Engine Configuration",
        "Inspect toolchain, JavaFX, cache, and build settings.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_NEUTRAL,
        this::showEngineConfiguration));
    engine.addSeparator();
    engine.add(hubMenuItem(
        "Open gradle.properties",
        "Edit the root Gradle configuration file.",
        CommandIcon.Kind.EDIT,
        ACCENT_NEUTRAL,
        this::openEngineConfiguration));
    engine.add(hubMenuItem(
        "Copy Environment Summary",
        "Copy a support-ready engine and host summary.",
        CommandIcon.Kind.CHECK,
        ACCENT_NEUTRAL,
        this::copyEngineEnvironmentSummary));
    engine.addSeparator();
    JMenu plugins = hubMenu("Plugins", ACCENT_DEV, KeyEvent.VK_P);
    plugins.add(menuStatusCard(
        "Plugin bundles",
        "Verify and load JARs without running plugin code",
        ACCENT_DEV));
    plugins.addSeparator();
    plugins.add(hubMenuItem(
        "Manage Plugins…",
        "Inspect installed plugin bundles, verify their manifests and entrypoints, or load a verified JAR.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_DEV,
        this::showPluginManager));
    plugins.add(hubMenuItem(
        "Open User Plugin Folder",
        "Open the user-wide plugin folder used by every JVN project.",
        CommandIcon.Kind.ABOUT,
        ACCENT_DEV,
        () -> revealHubFolder("plugins", Paths.get(System.getProperty("user.home", "."), ".jvn", "plugins"))));
    if (projectRoot != null) {
      plugins.add(hubMenuItem(
          "Open Project Plugin Folder",
          "Open this project’s plugin folder.",
          CommandIcon.Kind.ABOUT,
          ACCENT_DEV,
          () -> revealHubFolder("project plugins", projectRoot.resolve("plugins"))));
    }
    engine.add(plugins);
    engine.addSeparator();
    engine.add(withAccelerator(hubMenuItem(
        "Refresh Engine Metadata",
        "Reload the engine version, rendering preferences, and menu status.",
        CommandIcon.Kind.REFRESH,
        ACCENT_NEUTRAL,
        this::refreshFromDisk), KeyEvent.VK_F5, 0));

    JMenu build = hubMenu("Build", ACCENT_GREEN, KeyEvent.VK_B);
    build.add(menuStatusCard(
        busy ? "Build system busy" : "Build system ready",
        developerModeEnabled ? describeGradleOptions() : "Standard cached Gradle execution",
        ACCENT_GREEN));
    build.addSeparator();
    JMenuItem compileAll = hubMenuItem(
        "Compile All Modules",
        "Compile the complete workspace without packaging outputs.",
        CommandIcon.Kind.BUILD,
        ACCENT_GREEN,
        () -> guardedRun("Compile All Modules", () -> runGradle("compileAll", "Compile All Modules")));
    compileAll.setEnabled(!busy);
    build.add(compileAll);
    JMenuItem buildAll = hubMenuItem(
        "Build All Modules",
        "Run the full workspace build.",
        CommandIcon.Kind.LAUNCHER,
        ACCENT_GREEN,
        () -> clickIfAvailable(buildAllButton));
    buildAll.setEnabled(!busy);
    build.add(buildAll);
    JMenuItem quickCheck = hubMenuItem(
        "Quick Verification",
        "Run the fast engine verification path.",
        CommandIcon.Kind.CHECK,
        ACCENT_GREEN,
        () -> guardedRun("Quick Verification", () -> runGradle("quickCheck", "Quick Verification")));
    quickCheck.setEnabled(!busy);
    build.add(quickCheck);
    JMenuItem tests = hubMenuItem(
        "Run Test Suite",
        "Execute the complete automated test suite.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_GREEN,
        () -> clickIfAvailable(runTestsButton));
    tests.setEnabled(!busy);
    build.add(tests);
    build.addSeparator();
    build.add(hubMenuItem(
        "Gradle Options",
        "Configure diagnostic and dependency flags used in Developer Mode.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_GREEN,
        this::showGradleOptionsDialog));
    JMenuItem shortcuts = hubMenuItem(
        "Install Platform Shortcuts",
        "Create native desktop and application-menu launchers.",
        CommandIcon.Kind.SHORTCUT,
        ACCENT_GREEN,
        () -> clickIfAvailable(buildShortcutsButton));
    shortcuts.setEnabled(!busy);
    build.add(shortcuts);

    JMenu sourceControl = hubMenu("Source Control", ACCENT_MAINTENANCE, KeyEvent.VK_S);
    sourceControl.add(menuStatusCard(branch, updateSummary, ACCENT_MAINTENANCE));
    sourceControl.addSeparator();
    JMenuItem checkUpdates = hubMenuItem(
        "Check for Engine Updates",
        "Fetch and compare the local checkout with origin/stable.",
        CommandIcon.Kind.REFRESH,
        ACCENT_MAINTENANCE,
        () -> checkIncomingUpdates(true));
    checkUpdates.setEnabled(!busy && !updateCheckRunning.get());
    sourceControl.add(checkUpdates);
    JMenuItem update = hubMenuItem(
        "Update from Stable",
        "Run the guarded stable update and recovery flow.",
        CommandIcon.Kind.LAUNCHER,
        ACCENT_MAINTENANCE,
        () -> clickIfAvailable(updateEngineButton));
    update.setEnabled(!busy);
    sourceControl.add(update);
    sourceControl.addSeparator();
    sourceControl.add(hubMenuItem(
        "Open GitHub Repository",
        "Open the JVN source repository in a browser.",
        CommandIcon.Kind.DOCUMENTATION,
        ACCENT_MAINTENANCE,
        this::openSourceRepository));
    sourceControl.add(hubMenuItem(
        "Copy Current Branch",
        "Copy the active Git branch name.",
        CommandIcon.Kind.CHECK,
        ACCENT_MAINTENANCE,
        this::copyCurrentBranch));

    JMenu tools = hubMenu("Tools", ACCENT_TOOLS, KeyEvent.VK_T);
    tools.add(menuStatusCard(
        busy ? "Background task active" : "Tooling ready",
        busy ? HubText.firstNonBlank(activeStepLabel, "Working") : "No background task is running",
        ACCENT_TOOLS));
    tools.add(menuStatusCard(
        "Application JVM",
        jvmLaunchSettings.summary(),
        ACCENT_TOOLS));
    tools.addSeparator();
    JMenu checks = hubMenu("Build & Verify", ACCENT_TOOLS);
    JMenuItem toolsQuickCheck = hubMenuItem("Quick Verification", "Compile all modules and run the core/runtime tests.",
        CommandIcon.Kind.DIAGNOSTICS, ACCENT_TOOLS, () -> runGradle("quickCheck", "Quick Verification"));
    toolsQuickCheck.setEnabled(!busy);
    checks.add(toolsQuickCheck);
    JMenuItem prepareEditor = hubMenuItem("Prepare Editor Launch", "Compile the editor and refresh its direct-launch cache.",
        CommandIcon.Kind.REFRESH, ACCENT_TOOLS, () -> runGradle(":editor:prepareFastLaunch", "Prepare Editor Launch"));
    prepareEditor.setEnabled(!busy);
    checks.add(prepareEditor);
    tools.add(checks);
    JMenu profiling = hubMenu("Performance & Recordings", ACCENT_TOOLS);
    JMenuItem record = hubMenuItem("Record Editor Session (JFR)",
        "Record CPU, memory allocation, and garbage collection; close the editor to finish the recording.",
        CommandIcon.Kind.PLAY, ACCENT_TOOLS, () -> guardedRun("Profile Editor", this::runProfiledEditor));
    record.setEnabled(!busy);
    profiling.add(record);
    profiling.add(hubMenuItem("Open Recordings Folder", "Open saved Java Flight Recorder sessions.",
        CommandIcon.Kind.DOCUMENTATION, ACCENT_TOOLS, () -> revealHubFolder("recordings",
            RenderPipelineSettings.profileDirectory(System.getProperty("os.name", ""),
                Path.of(System.getProperty("user.home", ".")), System.getenv()))));
    profiling.add(hubMenuItem("Copy Performance Setup", "Copy renderer, preview budget, and JVM settings for comparison.",
        CommandIcon.Kind.CHECK, ACCENT_TOOLS, () -> {
          Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
              new StringSelection(renderPipelineSummary() + "\nApplication JVM: " + jvmLaunchSettings.summary()), null);
          setStatus("Performance setup copied", ACCENT_TOOLS);
        }));
    tools.add(profiling);
    tools.add(hubMenuItem(
        "JVM Memory Settings...",
        "Set real heap, garbage collector, and out-of-memory options for managed application launches.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_TOOLS,
        this::showJvmMemorySettingsDialog));
    tools.add(hubMenuItem(
        "Run Diagnostics",
        "Run lightweight workspace, toolchain, and repository checks.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_TOOLS,
        this::showDiagnosticsReport));
    tools.add(hubMenuItem(
        "Show Hub Data Folder",
        "Open user-local Hub state.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_TOOLS,
        () -> revealHubFolder("data", Paths.get(System.getProperty("user.home", "."), ".jvn"))));
    tools.add(hubMenuItem(
        "Show Hub Logs",
        "Open Hub process and recovery logs.",
        CommandIcon.Kind.DOCUMENTATION,
        ACCENT_TOOLS,
        () -> revealHubFolder("logs", Paths.get(System.getProperty("user.home", "."), ".jvn", "logs"))));
    tools.addSeparator();
    JMenuItem cancel = hubMenuItem(
        "Cancel Running Task",
        busy ? "Stop the active Hub-managed process." : "No Hub-managed process is running.",
        CommandIcon.Kind.STOP,
        ACCENT_ERROR,
        this::cancelRunning);
    cancel.setEnabled(busy);
    tools.add(cancel);

    JMenu view = hubMenu("View", TEXT_SOFT, KeyEvent.VK_V);
    view.add(menuStatusCard(
        displayScaleSummary(),
        (developerModeEnabled ? "Developer Mode" : "Standard Mode")
            + " · " + (safeModeEnabled ? "Safe Mode" : "Normal launch guardrails"),
        TEXT_SOFT));
    view.add(menuStatusCard(
        "Performance monitor",
        performanceVisibilitySummary(),
        ACCENT_TOOLS));
    view.add(menuStatusCard(
        "Project Explorer icons",
        ProjectIconThemeSettings.summary(projectIconOptions),
        ACCENT_GREEN));
    view.addSeparator();
    view.add(buildUiScaleMenu());
    view.add(buildProjectIconThemeMenu());
    view.addSeparator();
    JCheckBoxMenuItem performanceGraph = hubCheckMenuItem(
        "Show Performance Graph",
        "Show or hide the scrolling CPU, heap, and Hub-task history graph.",
        ACCENT_TOOLS,
        performanceGraphVisible);
    performanceGraph.addActionListener(e -> setPerformanceGraphVisible(performanceGraph.isSelected()));
    view.add(performanceGraph);
    JCheckBoxMenuItem performanceChips = hubCheckMenuItem(
        "Show Performance Metric Chips",
        "Show or hide the CPU, JVM heap, thread, and Hub-task metric chips.",
        ACCENT_TOOLS,
        performanceChipsVisible);
    performanceChips.addActionListener(e -> setPerformanceChipsVisible(performanceChips.isSelected()));
    view.add(performanceChips);
    JCheckBoxMenuItem tooltips = hubCheckMenuItem(
        "Show Tooltips",
        "Show or hide contextual help popups throughout Engine Hub.",
        ACCENT_NEUTRAL,
        tooltipsEnabled);
    tooltips.addActionListener(e -> setTooltipsEnabled(tooltips.isSelected()));
    view.add(tooltips);
    view.addSeparator();
    JCheckBoxMenuItem safeMode = hubCheckMenuItem(
        "Safe Mode",
        "Enable guarded launches and update recovery.",
        ACCENT_SAFE,
        safeModeEnabled);
    safeMode.addActionListener(e -> setSafeModeEnabled(safeMode.isSelected()));
    view.add(safeMode);
    JCheckBoxMenuItem developerMode = hubCheckMenuItem(
        "Developer Mode",
        "Expose test, Gradle, and engineering diagnostics without resizing the Hub.",
        ACCENT_DEV,
        developerModeEnabled);
    developerMode.addActionListener(e -> setDeveloperModeEnabled(developerMode.isSelected()));
    view.add(developerMode);

    JMenu help = hubMenu("Help", TEXT_SOFT, KeyEvent.VK_H);
    help.add(menuStatusCard("JVN " + version, "Documentation and install information", TEXT_SOFT));
    help.addSeparator();
    help.add(hubMenuItem(
        "Documentation",
        "Open the public JVN documentation website.",
        CommandIcon.Kind.DOCUMENTATION,
        TEXT_SOFT,
        this::openDocumentationWebsite));
    help.add(hubMenuItem(
        "License & Terms",
        "Review terms, record acceptance, and export a local receipt.",
        CommandIcon.Kind.ABOUT,
        TEXT_SOFT,
        () -> LicenseAcceptanceDialog.show(frame, version)));
    help.addSeparator();
    help.add(hubMenuItem(
        "About Engine Hub",
        "Show version, revision, install, Java, OS, and display details.",
        CommandIcon.Kind.ABOUT,
        TEXT_SOFT,
        this::showAboutReport));

    bar.add(file);
    bar.add(engine);
    bar.add(buildRenderPipelineMenu());
    bar.add(build);
    bar.add(sourceControl);
    bar.add(tools);
    if (developerModeEnabled) bar.add(buildDeveloperModeMenu());
    if (safeModeEnabled) bar.add(buildSafeModeMenu());
    bar.add(view);
    bar.add(help);
    for (int index = 0; index < bar.getMenuCount(); index++) {
      JMenu heading = bar.getMenu(index);
      heading.setOpaque(false);
      heading.setForeground(TEXT_PRIMARY);
    }
    return bar;
  }

  private void showPluginManager() {
    HubPluginManagerDialog dialog = new HubPluginManagerDialog(frame, projectRoot, () -> {
      statusLabel.setText("Plugin folders changed. Reload the project in the editor to apply the new plugin set.");
    });
    dialog.setVisible(true);
  }

  private JMenu buildDeveloperModeMenu() {
    boolean busy = runningProcess.get() != null;
    JMenu developer = hubMenu("Developer", ACCENT_DEV, KeyEvent.VK_D);
    developer.add(menuStatusCard(
        "Developer Mode active",
        describeGradleOptions(),
        ACCENT_DEV));
    developer.addSeparator();
    JMenuItem compile = hubMenuItem(
        "Compile All Modules",
        "Compile the workspace with Developer Mode launch flags.",
        CommandIcon.Kind.BUILD,
        ACCENT_DEV,
        () -> guardedRun("Compile All Modules", () -> runGradle("compileAll", "Compile All Modules")));
    compile.setEnabled(!busy);
    developer.add(compile);
    JMenuItem verify = hubMenuItem(
        "Quick Verification",
        "Run the fast engineering verification path.",
        CommandIcon.Kind.CHECK,
        ACCENT_DEV,
        () -> guardedRun("Quick Verification", () -> runGradle("quickCheck", "Quick Verification")));
    verify.setEnabled(!busy);
    developer.add(verify);
    JMenuItem tests = hubMenuItem(
        "Run Full Test Suite",
        "Execute every automated test.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_DEV,
        () -> clickIfAvailable(runTestsButton));
    tests.setEnabled(!busy);
    developer.add(tests);
    developer.addSeparator();
    developer.add(hubMenuItem(
        "Configure Gradle",
        "Configure stacktraces, logging, dependency, cache, daemon, and custom flags.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_DEV,
        this::showGradleOptionsDialog));
    developer.add(hubMenuItem(
        "Inspect Engine Diagnostics",
        "Run the Hub health report.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_DEV,
        this::showDiagnosticsReport));
    return developer;
  }

  private JMenu buildSafeModeMenu() {
    boolean busy = runningProcess.get() != null;
    JMenu safe = hubMenu("Safe Mode", ACCENT_SAFE, KeyEvent.VK_A);
    safe.add(menuStatusCard(
        "Safe Mode active",
        "Guarded launches · update recovery · preserved caches",
        ACCENT_SAFE));
    safe.addSeparator();
    JMenuItem runEditor = hubMenuItem(
        "Run Editor with Guardrails",
        "Launch the editor with safe-mode flags.",
        CommandIcon.Kind.SAFE,
        ACCENT_SAFE,
        () -> clickIfAvailable(runEditorButton));
    runEditor.setEnabled(!busy);
    safe.add(runEditor);
    JMenuItem update = hubMenuItem(
        "Update Stable with Recovery",
        "Update with autostash and interrupted-operation recovery.",
        CommandIcon.Kind.REFRESH,
        ACCENT_SAFE,
        () -> clickIfAvailable(updateEngineButton));
    update.setEnabled(!busy);
    safe.add(update);
    safe.addSeparator();
    safe.add(hubMenuItem(
        "Recheck Workspace Health",
        "Run workspace and repository diagnostics.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_SAFE,
        this::showDiagnosticsReport));
    safe.add(hubMenuItem(
        "Open Recovery Logs",
        "Open update and process recovery logs.",
        CommandIcon.Kind.DOCUMENTATION,
        ACCENT_SAFE,
        () -> revealHubFolder("logs", Paths.get(System.getProperty("user.home", "."), ".jvn", "logs"))));
    JMenuItem cancel = hubMenuItem(
        "Cancel Running Task",
        busy ? "Stop the active safe-mode process." : "No Hub-managed process is running.",
        CommandIcon.Kind.STOP,
        ACCENT_ERROR,
        this::cancelRunning);
    cancel.setEnabled(busy);
    safe.add(cancel);
    return safe;
  }

  private final RenderSession renderSession = new RenderSession();
  private JDialog dashboardWindow;
  private RenderDashboard dashboard;

  private void showRenderDashboard() {
    if (dashboardWindow != null && dashboardWindow.isDisplayable()) {
      dashboardWindow.toFront();
      return;
    }
    dashboardWindow = new JDialog(frame, "Render Pipeline", false);
    dashboardWindow.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dashboard = new RenderDashboard(renderSession, renderPipelineMode, renderPipelineOptions, new RenderDashboard.Actions() {
      @Override public boolean busy() {
        return renderSession.running || runningProcess.get() != null || !runEditorButton.isEnabled();
      }
      @Override public boolean save(RenderPipelineSettings.Mode mode, RenderPipelineSettings.Options options) {
        if (mode == renderPipelineMode && options.equals(renderPipelineOptions)) return true;
        try {
          RenderPipelineSettings.save(renderPipelinePreferencesFile, mode);
          try {
            RenderPipelineSettings.saveOptions(renderPipelineTuningFile, options);
          } catch (IOException failure) {
            RenderPipelineSettings.save(renderPipelinePreferencesFile, renderPipelineMode);
            throw failure;
          }
          renderPipelineMode = mode;
          renderPipelineOptions = options;
          refreshModeMenus();
          return true;
        } catch (IOException failure) {
          javax.swing.JOptionPane.showMessageDialog(dashboardWindow, failure.getMessage(), "Cannot save render settings",
              javax.swing.JOptionPane.ERROR_MESSAGE);
          return false;
        }
      }
      @Override public void run(String action) {
        switch (action) {
          case "probe", "benchmark" -> runGraphicsTool(action);
          case "editor" -> clickIfAvailable(runEditorButton);
          case "profile" -> guardedRun("Profile Editor", JvnHub.this::runProfiledEditor);
          case "stack" -> showRenderPipelineReport();
          case "graph" -> showRenderGraphViewer();
          case "copy" -> copyRenderPipelineSummary();
          case "stop" -> cancelRunning();
          default -> throw new IllegalArgumentException(action);
        }
      }
    });
    dashboard.setPreferredSize(uiDimension(790, 630));
    var scroll = new javax.swing.JScrollPane(dashboard);
    scroll.setBorder(null);
    scroll.getVerticalScrollBar().setUnitIncrement(ui(22));
    dashboardWindow.setContentPane(scroll);
    dashboardWindow.pack();
    var screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    dashboardWindow.setSize(Math.min(screen.width, dashboardWindow.getWidth()), Math.min(screen.height, dashboardWindow.getHeight()));
    dashboardWindow.setLocationRelativeTo(frame);
    dashboardWindow.setVisible(true);
  }

  private void runGraphicsTool(String action) {
    String label = "probe".equals(action) ? "Check Actual Renderer" : "Render Benchmark";
    if (HubVersion.isRunningFromSource() || !Files.isRegularFile(projectRoot.resolve(".jvn-desktop/editor.args"))) {
      runGradle(":editor:" + action + "Graphics", label);
    } else {
      var command = installedAppCommand(action, label);
      if (!command.isEmpty() && acquire(label, true)) startProcess(command, label);
    }
  }

  private JMenu buildRenderPipelineMenu() {
    boolean busy = runningProcess.get() != null;
    JMenu render = hubMenu("Render Pipeline", ACCENT_RENDER, KeyEvent.VK_R);
    render.add(hubMenuItem("Render Pipeline Dashboard…", "Choose a preset, monitor rendering and compare benchmarks.",
        CommandIcon.Kind.DIAGNOSTICS, ACCENT_RENDER, this::showRenderDashboard));
    render.addSeparator();
    render.add(menuStatusCard(
        "Next launch · " + renderPipelineMode.displayName(),
        renderPipelineMode.backendOrder(System.getProperty("os.name", "")),
        ACCENT_RENDER));
    render.add(menuStatusCard(
        "VSync " + (renderPipelineOptions.vsync() ? "on" : "off")
            + " · Dirty regions " + (renderPipelineOptions.dirtyRegions() ? "on" : "off"),
        "Preview budget · " + RenderPipelineSettings.previewBudgetSummary(renderPipelineOptions),
        ACCENT_RENDER));
    if (renderPipelineOptions.diagnosticsEnabled()) {
      render.add(menuStatusCard(
          "Render diagnostics active",
          "Visualization and logging may reduce frame rate",
          ACCENT_ERROR));
    }
    render.addSeparator();

    ButtonGroup profiles = new ButtonGroup();
    addRenderPipelineChoice(
        render,
        profiles,
        "Adaptive Selection (Recommended)",
        RenderPipelineSettings.Mode.AUTO);
    addRenderPipelineChoice(
        render,
        profiles,
        "GPU Preferred (Safe Fallback)",
        RenderPipelineSettings.Mode.HARDWARE);
    addRenderPipelineChoice(
        render,
        profiles,
        "Software Compatibility",
        RenderPipelineSettings.Mode.SOFTWARE);

    render.addSeparator();
    JMenu budget = hubMenu("Preview Frame Budget", ACCENT_RENDER);
    ButtonGroup budgets = new ButtonGroup();
    int[] frameRates = {0, 30, 60, 120};
    String[] budgetLabels = {"Automatic (Recommended)", "Efficient — 30 FPS", "Balanced — 60 FPS", "High Refresh — 120 FPS"};
    for (int i = 0; i < frameRates.length; i++) {
      int fps = frameRates[i];
      JRadioButtonMenuItem choice = new HelpRadioButtonMenuItem(budgetLabels[i], renderPipelineOptions.previewMaxFps() == fps);
      styleMenuItem(choice, ACCENT_RENDER);
      choice.setToolTipText("Caps editor preview draw work. Display refresh and the editor frame limit still apply; game runtime is unchanged.");
      choice.addActionListener(event -> setRenderPipelineOptions(
          renderPipelineOptions.withPreviewMaxFps(fps), "Preview frame budget"));
      budgets.add(choice);
      budget.add(choice);
    }
    render.add(budget);
    JMenu performance = hubMenu("Advanced Rendering", ACCENT_RENDER);
    performance.setToolTipText("Tune presentation, redraw, culling, and vector-shape caching.");
    JCheckBoxMenuItem vsync = hubCheckMenuItem(
        "Display Synchronization (VSync)",
        "Synchronize Prism presentation to the display refresh cycle.",
        ACCENT_RENDER,
        renderPipelineOptions.vsync());
    vsync.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withVsync(vsync.isSelected()),
        "Display synchronization"));
    performance.add(vsync);

    JCheckBoxMenuItem dirtyRegions = hubCheckMenuItem(
        "Dirty-Region Rendering",
        "Redraw changed areas instead of repainting the whole scene.",
        ACCENT_RENDER,
        renderPipelineOptions.dirtyRegions());
    dirtyRegions.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withDirtyRegions(dirtyRegions.isSelected()),
        "Dirty-region rendering"));
    performance.add(dirtyRegions);

    JCheckBoxMenuItem occlusion = hubCheckMenuItem(
        "Occlusion Culling",
        "Skip obscured content while dirty-region rendering is active.",
        ACCENT_RENDER,
        renderPipelineOptions.occlusionCulling());
    occlusion.setEnabled(renderPipelineOptions.dirtyRegions());
    occlusion.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withOcclusionCulling(occlusion.isSelected()),
        "Occlusion culling"));
    performance.add(occlusion);

    JMenu shapeCache = hubMenu("Shape Cache", ACCENT_RENDER);
    shapeCache.setToolTipText("Choose how aggressively Prism caches vector shapes.");
    ButtonGroup cacheChoices = new ButtonGroup();
    addShapeCacheChoice(shapeCache, cacheChoices, RenderPipelineSettings.ShapeCache.COMPLEX);
    addShapeCacheChoice(shapeCache, cacheChoices, RenderPipelineSettings.ShapeCache.ALL);
    addShapeCacheChoice(shapeCache, cacheChoices, RenderPipelineSettings.ShapeCache.OFF);
    performance.add(shapeCache);
    render.add(performance);

    JMenu diagnostics = hubMenu("Render Diagnostics", ACCENT_RENDER);
    diagnostics.setToolTipText("Temporarily inspect Prism startup, redraw, and overdraw behavior.");
    JCheckBoxMenuItem verbose = hubCheckMenuItem(
        "Verbose Pipeline Startup",
        "Print JavaFX Prism pipeline selection and capabilities at startup.",
        ACCENT_RENDER,
        renderPipelineOptions.verbose());
    verbose.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withVerbose(verbose.isSelected()),
        "Verbose pipeline startup"));
    diagnostics.add(verbose);

    JCheckBoxMenuItem showDirty = hubCheckMenuItem(
        "Visualize Dirty Regions",
        "Overlay repainted regions during a short diagnostic session.",
        ACCENT_RENDER,
        renderPipelineOptions.showDirtyRegions());
    showDirty.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withShowDirtyRegions(showDirty.isSelected()),
        "Dirty-region visualization"));
    diagnostics.add(showDirty);

    JCheckBoxMenuItem showOverdraw = hubCheckMenuItem(
        "Visualize Overdraw",
        "Highlight repeatedly rendered pixels during a short diagnostic session.",
        ACCENT_RENDER,
        renderPipelineOptions.showOverdraw());
    showOverdraw.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withShowOverdraw(showOverdraw.isSelected()),
        "Overdraw visualization"));
    diagnostics.add(showOverdraw);

    JCheckBoxMenuItem printGraph = hubCheckMenuItem(
        "Print Render Graph",
        "Capture JavaFX slow-pulse render trees for the Hub viewer on the next launch.",
        ACCENT_RENDER,
        renderPipelineOptions.printRenderGraph());
    printGraph.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withPrintRenderGraph(printGraph.isSelected()),
        "Render-graph logging"));
    diagnostics.add(printGraph);
    diagnostics.addSeparator();
    diagnostics.add(hubMenuItem(
        "Open Render Graph Viewer...",
        "View, refresh, copy, or clear the latest captured JavaFX render tree.",
        CommandIcon.Kind.ABOUT,
        ACCENT_RENDER,
        this::showRenderGraphViewer));
    JMenuItem profileEditor = hubMenuItem(
        "Launch Editor with Java Flight Recorder...",
        "Record CPU, allocation, GC, and JavaFX submission activity while using the selected GPU pipeline.",
        CommandIcon.Kind.PLAY,
        ACCENT_RENDER,
        () -> guardedRun("Profile Editor", this::runProfiledEditor));
    profileEditor.setEnabled(!busy);
    diagnostics.add(profileEditor);
    JMenuItem disableDiagnostics = hubMenuItem(
        "Disable All Render Diagnostics",
        renderPipelineOptions.diagnosticsEnabled()
            ? "Turn off every performance-sensitive render overlay and log."
            : "No render diagnostics are currently active.",
        CommandIcon.Kind.STOP,
        ACCENT_RENDER,
        this::disableRenderDiagnostics);
    disableDiagnostics.setEnabled(renderPipelineOptions.diagnosticsEnabled());
    diagnostics.add(disableDiagnostics);
    render.add(diagnostics);

    JCheckBoxMenuItem glxRecovery = hubCheckMenuItem(
        "Automatic Mesa GLX Recovery (Linux)",
        "Retry a broken default GLX provider with Mesa during managed Linux launches.",
        ACCENT_RENDER,
        renderPipelineOptions.linuxGlxRecovery());
    glxRecovery.setEnabled(System.getProperty("os.name", "")
        .toLowerCase(Locale.ROOT)
        .contains("linux"));
    glxRecovery.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withLinuxGlxRecovery(glxRecovery.isSelected()),
        "Linux GLX recovery"));
    if (glxRecovery.isEnabled()) render.add(glxRecovery);

    render.addSeparator();
    JMenuItem launch = hubMenuItem(
        "Launch Editor with This Pipeline",
        "Start the editor with the selected pipeline and tuning options.",
        CommandIcon.Kind.PLAY,
        ACCENT_RENDER,
        () -> clickIfAvailable(runEditorButton));
    launch.setEnabled(!busy);
    render.add(launch);
    JMenuItem probe = hubMenuItem("Check Actual Renderer", "Start JavaFX briefly and report the initialized backend in the console.",
        CommandIcon.Kind.DIAGNOSTICS, ACCENT_RENDER, () -> runGraphicsTool("probe"));
    probe.setEnabled(!busy);
    render.add(probe);
    render.add(hubMenuItem(
        "Inspect Render Stack...",
        "Show the selected backends, active tuning, and host graphics environment.",
        CommandIcon.Kind.ABOUT,
        ACCENT_RENDER,
        this::showRenderPipelineReport));
    render.add(hubMenuItem(
        "Copy Render Stack Summary",
        "Copy a support-ready rendering report.",
        CommandIcon.Kind.CHECK,
        ACCENT_RENDER,
        this::copyRenderPipelineSummary));
    render.addSeparator();
    render.add(hubMenuItem(
        "Open Render Pipeline Settings",
        "Edit the persisted rendering preferences file.",
        CommandIcon.Kind.EDIT,
        ACCENT_RENDER,
        this::openRenderPipelinePreferences));
    render.add(hubMenuItem(
        "Reset All Rendering Defaults",
        "Restore adaptive selection and all recommended performance settings.",
        CommandIcon.Kind.REFRESH,
        ACCENT_RENDER,
        this::resetRenderPipelineDefaults));
    return render;
  }

  private void addRenderPipelineChoice(
      JMenu menu,
      ButtonGroup profiles,
      String label,
      RenderPipelineSettings.Mode mode) {
    JRadioButtonMenuItem item = new HelpRadioButtonMenuItem(label, renderPipelineMode == mode);
    styleMenuItem(item, ACCENT_RENDER);
    item.setToolTipText(mode.description());
    item.addActionListener(e -> setRenderPipelineMode(mode));
    profiles.add(item);
    menu.add(item);
  }

  private void addShapeCacheChoice(
      JMenu menu,
      ButtonGroup choices,
      RenderPipelineSettings.ShapeCache cache) {
    JRadioButtonMenuItem item = new HelpRadioButtonMenuItem(
        cache.displayName(),
        renderPipelineOptions.shapeCache() == cache);
    styleMenuItem(item, ACCENT_RENDER);
    item.setToolTipText(switch (cache) {
      case COMPLEX -> "Cache complex vector shapes while leaving simple shapes on the direct path.";
      case ALL -> "Cache simple and complex shapes; may trade additional memory for lower rasterization work.";
      case OFF -> "Disable Prism shape caching for compatibility or cache-related diagnostics.";
    });
    item.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withShapeCache(cache),
        "Shape cache"));
    choices.add(item);
    menu.add(item);
  }

  private JMenu buildUiScaleMenu() {
    JMenu scale = hubMenu("UI Scale", TEXT_SOFT);
    scale.setBackground(PANEL_BG);
    scale.setToolTipText("Resize the complete Hub interface or fit it automatically to this display.");
    ButtonGroup choices = new ButtonGroup();
    boolean automatic = automaticUiScaleSelected();
    addScaleChoice(scale, choices, "Auto (Fit Display)", Double.NaN, automatic);
    addScaleChoice(scale, choices, "Compact (75%)", 0.75, !automatic && nearScale(0.75));
    addScaleChoice(scale, choices, "Small (85%)", 0.85, !automatic && nearScale(0.85));
    addScaleChoice(scale, choices, "Default (100%)", 1.0, !automatic && nearScale(1.0));
    addScaleChoice(scale, choices, "Large (125%)", 1.25, !automatic && nearScale(1.25));
    scale.addSeparator();
    JMenuItem custom = hubMenuItem(
        "Custom Scale...",
        "Enter a fixed Hub scale from 75% through 185%.",
        CommandIcon.Kind.OPTIONS,
        TEXT_SOFT,
        this::showCustomUiScaleDialog);
    custom.setEnabled(runningProcess.get() == null);
    scale.add(custom);
    return scale;
  }

  private JMenu buildProjectIconThemeMenu() {
    ProjectIconThemeSettings.Options options = projectIconOptions;
    JMenu icons = hubMenu("Project Explorer Icons", ACCENT_GREEN);
    icons.setToolTipText(
        "Choose the icon source, installed Linux theme, size, semantic variants, and fallback behavior.");
    icons.add(menuStatusCard(
        options.source().displayName(),
        ProjectIconThemeSettings.resolvedTheme(options) + " · " + options.size() + " px",
        ACCENT_GREEN));
    icons.add(menuStatusCard(
        "Detected desktop theme",
        ProjectIconThemeSettings.detectedDesktopTheme(),
        TEXT_SOFT));
    icons.addSeparator();

    JMenu source = hubMenu("Icon Source", ACCENT_GREEN);
    ButtonGroup sourceChoices = new ButtonGroup();
    for (ProjectIconThemeSettings.Source candidate : ProjectIconThemeSettings.Source.values()) {
      JRadioButtonMenuItem item = new HelpRadioButtonMenuItem(
          candidate.displayName(),
          options.source() == candidate);
      styleMenuItem(item, ACCENT_GREEN);
      item.setToolTipText(candidate.description());
      item.addActionListener(e -> {
        ProjectIconThemeSettings.Options requested = projectIconOptions.withSource(candidate);
        if (candidate == ProjectIconThemeSettings.Source.THEME && requested.theme().isBlank()) {
          requested = requested.withTheme(ProjectIconThemeSettings.detectedDesktopTheme());
        }
        setProjectIconOptions(requested, "Icon source");
      });
      sourceChoices.add(item);
      source.add(item);
    }
    icons.add(source);

    JMenu size = hubMenu("Icon Size", ACCENT_GREEN);
    ButtonGroup sizeChoices = new ButtonGroup();
    addProjectIconSizeChoice(size, sizeChoices, "Compact (14 px)", 14);
    addProjectIconSizeChoice(size, sizeChoices, "Small (16 px)", 16);
    addProjectIconSizeChoice(size, sizeChoices, "Standard (18 px)", 18);
    addProjectIconSizeChoice(size, sizeChoices, "Comfortable (20 px)", 20);
    addProjectIconSizeChoice(size, sizeChoices, "Large (22 px)", 22);
    size.addSeparator();
    size.add(hubMenuItem(
        "Custom Size...",
        "Enter any Project Explorer icon size from 12 through 28 pixels.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_GREEN,
        this::showProjectIconThemeDialog));
    icons.add(size);

    icons.addSeparator();
    JCheckBoxMenuItem folderVariants = hubCheckMenuItem(
        "Semantic Folder Icons",
        "Use specialized artwork for assets, audio, exports, documents, and other known folders.",
        ACCENT_GREEN,
        options.folderVariants());
    folderVariants.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withFolderVariants(folderVariants.isSelected()),
        "Semantic folder icons"));
    icons.add(folderVariants);

    JCheckBoxMenuItem fileVariants = hubCheckMenuItem(
        "File-Type Icons",
        "Use distinct theme icons for source, image, audio, archive, document, and executable files.",
        ACCENT_GREEN,
        options.fileTypeVariants());
    fileVariants.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withFileTypeVariants(fileVariants.isSelected()),
        "File-type icons"));
    icons.add(fileVariants);

    JCheckBoxMenuItem inheritance = hubCheckMenuItem(
        "Follow Theme Inheritance",
        "Search inherited themes, Adwaita, and hicolor when the selected theme lacks an icon.",
        ACCENT_GREEN,
        options.inheritTheme());
    inheritance.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withInheritTheme(inheritance.isSelected()),
        "Theme inheritance"));
    icons.add(inheritance);

    JCheckBoxMenuItem bundledFallback = hubCheckMenuItem(
        "Use JVN Default Fallback Icons",
        "Use JVN's previous bundled SVG pack when a Linux theme has no JavaFX-compatible PNG entry.",
        ACCENT_GREEN,
        options.bundledFallback());
    bundledFallback.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withBundledFallback(bundledFallback.isSelected()),
        "Bundled icon fallback"));
    icons.add(bundledFallback);

    JCheckBoxMenuItem smooth = hubCheckMenuItem(
        "Smooth Icon Scaling",
        "Use filtered image scaling; disable it for crisp pixel-oriented icon packs.",
        ACCENT_GREEN,
        options.smoothScaling());
    smooth.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withSmoothScaling(smooth.isSelected()),
        "Icon scaling"));
    icons.add(smooth);

    icons.addSeparator();
    icons.add(hubMenuItem(
        "Configure and Preview...",
        "Open the complete Project Explorer icon-theme configuration and live preview.",
        CommandIcon.Kind.OPTIONS,
        ACCENT_GREEN,
        this::showProjectIconThemeDialog));
    icons.add(hubMenuItem(
        "Open Settings File",
        "Open the shared project-icons.properties file used by the editor.",
        CommandIcon.Kind.EDIT,
        ACCENT_GREEN,
        this::openProjectIconSettingsFile));
    icons.add(hubMenuItem(
        "Restore Icon Defaults",
        "Follow the desktop theme at 18 px with semantic icons and safe fallbacks.",
        CommandIcon.Kind.REFRESH,
        ACCENT_GREEN,
        this::resetProjectIconOptions));
    return icons;
  }

  private void addProjectIconSizeChoice(
      JMenu menu,
      ButtonGroup choices,
      String label,
      int iconSize) {
    JRadioButtonMenuItem item = new HelpRadioButtonMenuItem(
        label,
        projectIconOptions.size() == iconSize);
    styleMenuItem(item, ACCENT_GREEN);
    item.setToolTipText("Render Project Explorer icons at " + iconSize + " logical pixels.");
    item.addActionListener(e -> setProjectIconOptions(
        projectIconOptions.withSize(iconSize),
        "Project icon size"));
    choices.add(item);
    menu.add(item);
  }

  private void showProjectIconThemeDialog() {
    JDialog dialog = new JDialog(frame, "Project Explorer Icon Theme", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

    JPanel root = new JPanel(new BorderLayout(0, ui(12)));
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));
    root.add(dialogHeader(
        "Project Explorer Icon Theme",
        "Configure Linux desktop artwork used across every editor file and project browser."),
        BorderLayout.NORTH);

    List<String> installedThemes = new ArrayList<>(ProjectIconThemeSettings.installedThemes());
    if (!projectIconOptions.theme().isBlank()
        && installedThemes.stream().noneMatch(projectIconOptions.theme()::equalsIgnoreCase)) {
      installedThemes.add(projectIconOptions.theme());
      installedThemes.sort(String.CASE_INSENSITIVE_ORDER);
    }
    if (installedThemes.isEmpty()) installedThemes.add(ProjectIconThemeSettings.detectedDesktopTheme());

    JComboBox<String> source = projectIconCombo(List.of(
        ProjectIconThemeSettings.Source.DESKTOP.displayName(),
        ProjectIconThemeSettings.Source.THEME.displayName(),
        ProjectIconThemeSettings.Source.BUNDLED.displayName()));
    source.setToolTipText(
        "Desktop follows GTK, Installed Theme locks a theme name, and JVN Defaults uses the previous SVG pack.");
    source.setSelectedIndex(projectIconOptions.source().ordinal());

    JComboBox<String> theme = projectIconCombo(installedThemes);
    theme.setEditable(true);
    theme.setToolTipText("Select a detected theme or enter its exact freedesktop directory name.");
    if (theme.getEditor().getEditorComponent() instanceof JTextField themeEditor) {
      themeEditor.setBackground(BG);
      themeEditor.setForeground(TEXT_PRIMARY);
      themeEditor.setCaretColor(TEXT_PRIMARY);
    }
    String selectedTheme = projectIconOptions.theme().isBlank()
        ? ProjectIconThemeSettings.detectedDesktopTheme()
        : projectIconOptions.theme();
    theme.setSelectedItem(selectedTheme);

    JSpinner size = new JSpinner(new SpinnerNumberModel(
        projectIconOptions.size(),
        ProjectIconThemeSettings.MIN_ICON_SIZE,
        ProjectIconThemeSettings.MAX_ICON_SIZE,
        1));
    size.setToolTipText("Logical Project Explorer icon size, from 12 through 28 pixels.");
    styleProjectIconSpinner(size);

    JCheckBox folderVariants = optionCheckBox(
        "Semantic folder icons",
        "Differentiate assets, audio, exports, documents, and other recognized folders.",
        projectIconOptions.folderVariants());
    JCheckBox fileVariants = optionCheckBox(
        "File-type icons",
        "Differentiate source, image, audio, archive, document, and executable files.",
        projectIconOptions.fileTypeVariants());
    JCheckBox inheritance = optionCheckBox(
        "Follow freedesktop theme inheritance",
        "Search inherited themes plus Adwaita and hicolor for missing icons.",
        projectIconOptions.inheritTheme());
    JCheckBox bundledFallback = optionCheckBox(
        "Use JVN default SVGs as fallback icons",
        "Use the previous bundled Project Explorer pack when the selected desktop theme has no PNG icon.",
        projectIconOptions.bundledFallback());
    JCheckBox smooth = optionCheckBox(
        "Smooth image scaling",
        "Use filtered scaling for high-resolution desktop icons.",
        projectIconOptions.smoothScaling());

    JPanel form = new JPanel();
    form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
    form.setBackground(PANEL_BG);
    form.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(12, 14, 12, 14)));
    form.add(projectIconField(
        "Icon source",
        "Follow the desktop, lock a named installed theme, or use JVN's bundled artwork.",
        source));
    form.add(Box.createVerticalStrut(ui(8)));
    form.add(projectIconField(
        "Installed Linux theme",
        installedThemes.size() + " freedesktop theme" + (installedThemes.size() == 1 ? "" : "s")
            + " detected. Current desktop: " + ProjectIconThemeSettings.detectedDesktopTheme(),
        theme));
    form.add(Box.createVerticalStrut(ui(8)));
    form.add(projectIconField(
        "Icon size",
        "Any logical size from 12 through 28 pixels.",
        size));
    form.add(Box.createVerticalStrut(ui(8)));
    form.add(folderVariants);
    form.add(fileVariants);
    form.add(inheritance);
    form.add(bundledFallback);
    form.add(smooth);

    JPanel preview = new JPanel(new FlowLayout(FlowLayout.LEFT, ui(16), ui(8)));
    preview.setBackground(PRESSED_BG);
    preview.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(ACCENT_GREEN.darker()),
        uiPadding(8, 10, 8, 10)));
    preview.setAlignmentX(Component.LEFT_ALIGNMENT);
    preview.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(88)));

    JLabel previewStatus = new JLabel();
    previewStatus.setForeground(TEXT_MUTED);
    previewStatus.setFont(previewStatus.getFont().deriveFont(Font.PLAIN, uiFont(10f)));
    previewStatus.setAlignmentX(Component.LEFT_ALIGNMENT);

    JPanel center = new JPanel();
    center.setOpaque(false);
    center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
    form.setAlignmentX(Component.LEFT_ALIGNMENT);
    center.add(form);
    center.add(Box.createVerticalStrut(ui(10)));
    center.add(preview);
    center.add(Box.createVerticalStrut(ui(4)));
    center.add(previewStatus);
    JScrollPane settingsScroll = new JScrollPane(center);
    settingsScroll.setBorder(null);
    settingsScroll.setOpaque(false);
    settingsScroll.getViewport().setOpaque(false);
    settingsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    settingsScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
    settingsScroll.getVerticalScrollBar().setUnitIncrement(ui(18));
    styleScrollBar(settingsScroll.getVerticalScrollBar());
    root.add(settingsScroll, BorderLayout.CENTER);

    Runnable updatePreview = () -> {
      boolean installed = source.getSelectedIndex() == ProjectIconThemeSettings.Source.THEME.ordinal();
      theme.setEnabled(installed);
      ProjectIconThemeSettings.Options draft = projectIconOptionsFromControls(
          source, theme, size, folderVariants, fileVariants, inheritance, bundledFallback, smooth);
      updateProjectIconPreview(preview, previewStatus, draft);
    };
    source.addActionListener(e -> updatePreview.run());
    theme.addActionListener(e -> updatePreview.run());
    size.addChangeListener(e -> updatePreview.run());
    folderVariants.addActionListener(e -> updatePreview.run());
    fileVariants.addActionListener(e -> updatePreview.run());
    inheritance.addActionListener(e -> updatePreview.run());
    bundledFallback.addActionListener(e -> updatePreview.run());
    smooth.addActionListener(e -> updatePreview.run());
    updatePreview.run();

    FlatButton reset = new FlatButton(
        "Defaults",
        uiIcon(CommandIcon.Kind.REFRESH, 14),
        TEXT_SOFT);
    reset.addActionListener(e -> {
      ProjectIconThemeSettings.Options defaults = ProjectIconThemeSettings.Options.defaults();
      source.setSelectedIndex(defaults.source().ordinal());
      theme.setSelectedItem(ProjectIconThemeSettings.detectedDesktopTheme());
      size.setValue(defaults.size());
      folderVariants.setSelected(defaults.folderVariants());
      fileVariants.setSelected(defaults.fileTypeVariants());
      inheritance.setSelected(defaults.inheritTheme());
      bundledFallback.setSelected(defaults.bundledFallback());
      smooth.setSelected(defaults.smoothScaling());
      updatePreview.run();
    });

    FlatButton cancel = new FlatButton(
        "Cancel",
        uiIcon(CommandIcon.Kind.CLOSE, 14),
        TEXT_SOFT);
    cancel.addActionListener(e -> dialog.dispose());

    FlatButton apply = new FlatButton(
        "Apply Icon Theme",
        uiIcon(CommandIcon.Kind.CHECK, 14),
        ACCENT_GREEN);
    apply.addActionListener(e -> {
      ProjectIconThemeSettings.Options requested = projectIconOptionsFromControls(
          source, theme, size, folderVariants, fileVariants, inheritance, bundledFallback, smooth);
      dialog.dispose();
      setProjectIconOptions(requested, "Project Explorer icon theme");
    });

    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(8), 0));
    footer.setOpaque(false);
    footer.add(reset);
    footer.add(cancel);
    footer.add(apply);
    root.add(footer, BorderLayout.SOUTH);

    dialog.setContentPane(root);
    dialog.getRootPane().setDefaultButton(apply);
    dialog.pack();
    Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
    int targetWidth = Math.min(ui(640), Math.max(ui(480), screen.width - ui(80)));
    int targetHeight = Math.min(ui(650), Math.max(ui(520), screen.height - ui(100)));
    dialog.setMinimumSize(new Dimension(Math.min(targetWidth, ui(560)), Math.min(targetHeight, ui(520))));
    dialog.setSize(new Dimension(
        targetWidth,
        targetHeight));
    dialog.setLocationRelativeTo(frame);
    dialog.setVisible(true);
  }

  private JComboBox<String> projectIconCombo(List<String> values) {
    JComboBox<String> combo = new JComboBox<>(values.toArray(String[]::new));
    styleHubComboBox(combo, uiDimension(420, 34));
    combo.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(34)));
    combo.setAlignmentX(Component.LEFT_ALIGNMENT);
    return combo;
  }

  private void styleProjectIconSpinner(JSpinner spinner) {
    styleHubSpinner(spinner, uiDimension(420, 34));
    spinner.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(34)));
    spinner.setAlignmentX(Component.LEFT_ALIGNMENT);
  }

  private JPanel projectIconField(String labelText, String helpText, JComponent control) {
    JPanel field = new JPanel();
    field.setOpaque(false);
    field.setLayout(new BoxLayout(field, BoxLayout.Y_AXIS));
    JLabel label = new JLabel(labelText);
    label.setForeground(TEXT_SOFT);
    label.setFont(label.getFont().deriveFont(Font.BOLD, uiFont(11f)));
    JLabel help = new JLabel(helpText);
    help.setForeground(TEXT_MUTED);
    help.setFont(help.getFont().deriveFont(Font.PLAIN, uiFont(9.5f)));
    label.setAlignmentX(Component.LEFT_ALIGNMENT);
    help.setAlignmentX(Component.LEFT_ALIGNMENT);
    control.setAlignmentX(Component.LEFT_ALIGNMENT);
    field.setAlignmentX(Component.LEFT_ALIGNMENT);
    field.add(label);
    field.add(Box.createVerticalStrut(ui(3)));
    field.add(control);
    field.add(Box.createVerticalStrut(ui(3)));
    field.add(help);
    return field;
  }

  private ProjectIconThemeSettings.Options projectIconOptionsFromControls(
      JComboBox<String> source,
      JComboBox<String> theme,
      JSpinner size,
      JCheckBox folderVariants,
      JCheckBox fileVariants,
      JCheckBox inheritance,
      JCheckBox bundledFallback,
      JCheckBox smooth) {
    int sourceIndex = Math.max(0, source.getSelectedIndex());
    ProjectIconThemeSettings.Source[] sources = ProjectIconThemeSettings.Source.values();
    ProjectIconThemeSettings.Source selectedSource = sources[Math.min(sourceIndex, sources.length - 1)];
    Object themeValue = theme.getSelectedItem();
    return new ProjectIconThemeSettings.Options(
        selectedSource,
        themeValue == null ? "" : themeValue.toString(),
        ((Number) size.getValue()).intValue(),
        folderVariants.isSelected(),
        fileVariants.isSelected(),
        inheritance.isSelected(),
        bundledFallback.isSelected(),
        smooth.isSelected());
  }

  private void updateProjectIconPreview(
      JPanel preview,
      JLabel status,
      ProjectIconThemeSettings.Options options) {
    preview.removeAll();
    List<ProjectIconPreview> samples = List.of(
        new ProjectIconPreview("Folder", List.of("folder-pictures", "folder"), CommandIcon.Kind.FOLDER),
        new ProjectIconPreview("Java", List.of("text-x-java-source", "text-x-generic"), CommandIcon.Kind.JAVA),
        new ProjectIconPreview("Image", List.of("image-x-generic", "text-x-generic"), CommandIcon.Kind.IMAGE),
        new ProjectIconPreview("Script", List.of("text-x-script", "text-x-generic"), CommandIcon.Kind.DOCUMENT));
    int resolved = 0;
    for (ProjectIconPreview sample : samples) {
      JLabel tile = new JLabel(sample.label(), SwingConstants.CENTER);
      tile.setForeground(TEXT_SOFT);
      tile.setFont(tile.getFont().deriveFont(Font.PLAIN, uiFont(10f)));
      tile.setHorizontalTextPosition(SwingConstants.CENTER);
      tile.setVerticalTextPosition(SwingConstants.BOTTOM);
      tile.setIconTextGap(ui(5));
      Optional<Path> artwork = ProjectIconThemeSettings.previewIcon(options, sample.names());
      if (artwork.isPresent()) {
        ImageIcon raw = new ImageIcon(artwork.get().toString());
        int hint = options.smoothScaling() ? Image.SCALE_SMOOTH : Image.SCALE_FAST;
        tile.setIcon(new ImageIcon(raw.getImage().getScaledInstance(
            ui(options.size()), ui(options.size()), hint)));
        resolved++;
      } else {
        tile.setIcon(uiIcon(sample.fallback(), options.size()));
      }
      tile.setPreferredSize(uiDimension(76, 56));
      preview.add(tile);
    }
    String theme = ProjectIconThemeSettings.resolvedTheme(options);
    status.setText(options.source() == ProjectIconThemeSettings.Source.BUNDLED
        ? "JVN default SVG artwork · representative file types · applies on the next editor launch."
        : theme + " · " + resolved + "/" + samples.size()
            + " PNG samples resolved · applies on the next editor launch.");
    preview.revalidate();
    preview.repaint();
  }

  private void setProjectIconOptions(
      ProjectIconThemeSettings.Options requested,
      String changedSetting) {
    ProjectIconThemeSettings.Options options = requested == null
        ? ProjectIconThemeSettings.Options.defaults()
        : requested;
    try {
      ProjectIconThemeSettings.save(projectIconSettingsFile, options);
      projectIconOptions = options;
      String label = HubText.firstNonBlank(changedSetting, "Project icon setting");
      appendLog("[hub] project icon theme updated: " + ProjectIconThemeSettings.summary(options) + ".");
      setStatus(label + " updated", ACCENT_GREEN);
      setActivity(
          "Project Explorer icons updated",
          "The complete icon profile applies when the next editor process starts.",
          false,
          ACCENT_GREEN);
    } catch (IOException error) {
      appendLog("[hub] could not save project icon settings: " + error.getMessage());
      setStatus("Could not save Project Explorer icons", ACCENT_ERROR);
      setActivity(
          "Project icon theme unchanged",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(),
          false,
          ACCENT_ERROR);
    }
    refreshModeMenus();
  }

  private void resetProjectIconOptions() {
    setProjectIconOptions(ProjectIconThemeSettings.Options.defaults(), "Project icon defaults");
  }

  private void openProjectIconSettingsFile() {
    if (!Files.isRegularFile(projectIconSettingsFile)) {
      try {
        ProjectIconThemeSettings.save(projectIconSettingsFile, projectIconOptions);
      } catch (IOException error) {
        setStatus("Could not create Project Explorer icon settings", ACCENT_ERROR);
        return;
      }
    }
    try {
      Desktop desktop = Desktop.getDesktop();
      desktop.open(projectIconSettingsFile.toFile());
      setStatus("Opened Project Explorer icon settings", ACCENT_GREEN);
    } catch (Exception error) {
      appendLog("[hub] could not open project icon settings: " + error.getMessage());
      setStatus("Could not open Project Explorer icon settings", ACCENT_ERROR);
    }
  }

  private record ProjectIconPreview(String label, List<String> names, CommandIcon.Kind fallback) {}

  private void addScaleChoice(JMenu menu, ButtonGroup choices, String label, double value, boolean selected) {
    JRadioButtonMenuItem item = new HelpRadioButtonMenuItem(label, selected);
    styleMenuItem(item, TEXT_SOFT);
    item.setToolTipText(Double.isFinite(value)
        ? "Use a fixed " + Math.round(value * 100.0) + "% Hub scale."
        : "Choose a comfortable Hub scale from the current display bounds.");
    item.setEnabled(runningProcess.get() == null);
    item.addActionListener(e -> applyUiScale(value));
    choices.add(item);
    menu.add(item);
  }

  private boolean nearScale(double value) {
    return Math.abs(activeUiScale - value) < 0.01;
  }

  private void showCustomUiScaleDialog() {
    if (runningProcess.get() != null) {
      setStatus("UI scale is locked while a task is running", ACCENT_ERROR);
      return;
    }

    JDialog dialog = new JDialog(frame, "Custom UI Scale", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setResizable(false);

    JPanel root = new JPanel(new BorderLayout(0, ui(14)));
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));
    root.add(dialogHeader(
        "Custom UI Scale",
        "Set a fixed Engine Hub scale between 75% and 185%."), BorderLayout.NORTH);

    JPanel form = new JPanel();
    form.setOpaque(true);
    form.setBackground(PANEL_BG);
    form.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(12, 14, 12, 14)));
    form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

    JLabel inputLabel = new JLabel("Scale value");
    inputLabel.setForeground(TEXT_SOFT);
    inputLabel.setFont(inputLabel.getFont().deriveFont(Font.BOLD, uiFont(11f)));
    inputLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

    JTextField input = gradleTextField(String.format(Locale.ROOT, "%.0f%%", activeUiScale * 100.0));
    input.setToolTipText("Examples: 125, 125%, or 1.25");
    input.setAlignmentX(Component.LEFT_ALIGNMENT);
    input.setPreferredSize(uiDimension(300, 38));
    input.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(38)));
    input.selectAll();

    JLabel help = new JLabel("Examples: 125 · 125% · 1.25");
    help.setForeground(TEXT_MUTED);
    help.setFont(help.getFont().deriveFont(Font.PLAIN, uiFont(10f)));
    help.setAlignmentX(Component.LEFT_ALIGNMENT);

    JLabel validation = new JLabel(" ");
    validation.setForeground(ACCENT_ERROR);
    validation.setFont(validation.getFont().deriveFont(Font.BOLD, uiFont(10f)));
    validation.setAlignmentX(Component.LEFT_ALIGNMENT);

    form.add(inputLabel);
    form.add(Box.createVerticalStrut(ui(6)));
    form.add(input);
    form.add(Box.createVerticalStrut(ui(6)));
    form.add(help);
    form.add(Box.createVerticalStrut(ui(4)));
    form.add(validation);
    root.add(form, BorderLayout.CENTER);

    FlatButton cancel = new FlatButton(
        "Cancel",
        uiIcon(CommandIcon.Kind.CLOSE, 14),
        TEXT_SOFT);
    cancel.addActionListener(e -> dialog.dispose());

    FlatButton apply = new FlatButton(
        "Apply Scale",
        uiIcon(CommandIcon.Kind.CHECK, 14),
        ACCENT_NEUTRAL);
    apply.addActionListener(e -> {
      double scale = parseCustomUiScale(input.getText());
      if (!Double.isFinite(scale)) {
        validation.setText("Enter a value from 75% to 185%.");
        input.requestFocusInWindow();
        input.selectAll();
        return;
      }
      dialog.dispose();
      SwingUtilities.invokeLater(() -> applyUiScale(scale));
    });

    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(8), 0));
    footer.setOpaque(false);
    footer.add(cancel);
    footer.add(apply);
    root.add(footer, BorderLayout.SOUTH);

    dialog.setContentPane(root);
    dialog.getRootPane().setDefaultButton(apply);
    dialog.setSize(uiDimension(430, 300));
    dialog.setLocationRelativeTo(frame);
    dialog.setVisible(true);
  }

  private String performanceVisibilitySummary() {
    if (performanceGraphVisible && performanceChipsVisible) return "Graph and metric chips shown";
    if (performanceGraphVisible) return "Graph shown · metric chips hidden";
    if (performanceChipsVisible) return "Graph hidden · metric chips shown";
    return "Hidden · performance sampling paused";
  }

  private void setPerformanceGraphVisible(boolean visible) {
    performanceGraphVisible = visible;
    updatePerformanceVisibility("Performance graph " + (visible ? "shown" : "hidden"));
  }

  private void setPerformanceChipsVisible(boolean visible) {
    performanceChipsVisible = visible;
    updatePerformanceVisibility("Performance metric chips " + (visible ? "shown" : "hidden"));
  }

  private void updatePerformanceVisibility(String status) {
    savePerformanceVisibility();
    HubPerformancePanel monitor = performancePanel.get();
    if (monitor != null) monitor.applyVisibility(performanceGraphVisible, performanceChipsVisible);
    setStatus(status, ACCENT_TOOLS);
    refreshModeMenus();
  }

  private void setTooltipsEnabled(boolean enabled) {
    tooltipsEnabled = enabled;
    configureToolTipManager(enabled);
    saveTooltipVisibility();
    setStatus("Tooltips " + (enabled ? "shown" : "hidden"), ACCENT_NEUTRAL);
    refreshModeMenus();
  }

  private void applyUiScale(double requestedScale) {
    if (runningProcess.get() != null) {
      appendLog("[hub] UI scale cannot change while an action is running.");
      return;
    }
    boolean automatic = !Double.isFinite(requestedScale);
    double newScale = automatic ? DISPLAY_PROFILE.uiScale() : HubDisplayProfile.clampScale(requestedScale);
    saveUiScale(automatic ? "auto" : String.format(Locale.ROOT, "%.2f", newScale));
    if (Math.abs(activeUiScale - newScale) < 0.01) {
      frame.setJMenuBar(buildMenuBar());
      return;
    }

    activeUiScale = newScale;
    actionButtons.clear();
    activityPanel.removeAll();
    buildUi();
    setDeveloperModeEnabled(developerModeEnabled);
    setSafeModeEnabled(safeModeEnabled);
    frame.revalidate();
    frame.repaint();
    appendLog("[hub] UI scale changed to " + String.format(Locale.ROOT, "%.0f%%", newScale * 100.0) + ".");
  }

  private static String compactMenuPath(Path path) {
    if (path == null) return "Path unavailable";
    String text = path.toAbsolutePath().normalize().toString();
    int max = 54;
    return text.length() <= max ? text : "…" + text.substring(text.length() - max + 1);
  }

  private JPanel buildHeader() {
    JPanel header = new JPanel(new BorderLayout());
    header.setOpaque(false);

    // --- Left: vector logo + text stack -------------------------------------
    JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, ui(12), 0));
    left.setOpaque(false);

    JLabel logoLabel = new JLabel(new JvnLogoIcon(ui(124), ui(66)));
    left.add(logoLabel);

    JLabel title = new JLabel("Engine Hub");
    title.setForeground(TEXT_PRIMARY);
    title.setFont(title.getFont().deriveFont(Font.BOLD, uiFont(16f)));

    versionLabel.setText(HubVersion.formatVersionLabel(readDiskVersion()));
    versionLabel.setForeground(ACCENT_NEUTRAL);
    versionLabel.setFont(versionLabel.getFont().deriveFont(Font.BOLD, uiFont(10f)));

    JPanel titleBox = new JPanel();
    titleBox.setOpaque(false);
    titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
    title.setAlignmentX(Component.LEFT_ALIGNMENT);
    versionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
    titleBox.add(title);
    titleBox.add(Box.createVerticalStrut(ui(2)));
    titleBox.add(versionLabel);

    left.add(titleBox);
    header.add(left, BorderLayout.WEST);

    // --- Right: mode toggles and utility shortcuts ---------------------------
    developerModeButton = new DeveloperModeToggleButton();
    developerModeButton.addActionListener(e -> setDeveloperModeEnabled(developerModeButton.isSelected()));
    actionButtons.add(developerModeButton);

    safeModeButton = new SafeModeToggleButton();
    safeModeButton.addActionListener(e -> setSafeModeEnabled(safeModeButton.isSelected()));
    actionButtons.add(safeModeButton);

    diagnosticsButton = new HeaderIconButton(
        uiIcon(CommandIcon.Kind.DIAGNOSTICS, 24),
        "Diagnostics — run a lightweight health check");
    diagnosticsButton.addActionListener(e -> showDiagnosticsReport());
    actionButtons.add(diagnosticsButton);

    aboutButton = new HeaderIconButton(
        uiIcon(CommandIcon.Kind.ABOUT, 24),
        "About — version and install details");
    aboutButton.addActionListener(e -> showAboutReport());
    actionButtons.add(aboutButton);

    documentationButton = new HeaderIconButton(
        uiIcon(CommandIcon.Kind.DOCUMENTATION, 24),
        "Documentation — open the documentation website");
    documentationButton.addActionListener(e -> openDocumentationWebsite());
    actionButtons.add(documentationButton);

    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(6), 0));
    right.setOpaque(false);
    right.add(developerModeButton);
    right.add(safeModeButton);
    right.add(diagnosticsButton);
    right.add(aboutButton);
    right.add(documentationButton);
    header.add(right, BorderLayout.EAST);

    return header;
  }

  private JPanel buildCenter() {
    actionGrid = new JPanel(new GridLayout(3, 2, ui(10), ui(10)));
    actionGrid.setOpaque(false);

    runEditorButton = makeAction("Run Editor", "Launch the full JVN editor.",
        CommandIcon.Kind.EDITOR, null, () -> guardedRun("Run Editor", () -> runFastApp("editor", "Run Editor")));

    buildAllButton = makeAction("Build All", "Compile every module.",
        CommandIcon.Kind.BUILD, null, () -> guardedRun("Build All", () -> runGradle("build", "Build All")));

    runTestsButton = makeAction("Run Tests", "Developer Mode: execute the full test suite.",
        CommandIcon.Kind.TESTS, ACCENT_DEV, () -> runGradle("test", "Run Tests"));

    gradleOptionsButton = makeAction("Gradle Options", "Developer Mode: configure Gradle flags for hub actions.",
        CommandIcon.Kind.OPTIONS, ACCENT_DEV, this::showGradleOptionsDialog);

    buildShortcutsButton = makeAction("Build Shortcuts", "Install Start Menu / Applications shortcuts for this OS.",
        CommandIcon.Kind.SHORTCUT, null, () -> guardedRun("Build Shortcuts", this::installShortcuts));

    updateEngineButton = new UpdateEngineButton("Update Engine",
        uiIcon(CommandIcon.Kind.UPDATE, 26));
    updateEngineButton.setToolTipText("git pull --rebase " + EngineCheckout.ENGINE_UPDATE_REMOTE + " " + EngineCheckout.ENGINE_UPDATE_BRANCH);
    updateEngineButton.addActionListener(e -> updateEngine());
    actionButtons.add(updateEngineButton);
    rebuildActionGrid();

    JPanel workspace = new JPanel(new BorderLayout(0, ui(10)));
    workspace.setOpaque(false);
    HubPerformancePanel monitor = new HubPerformancePanel();
    performancePanel.set(monitor);
    workspace.add(monitor, BorderLayout.CENTER);

    JPanel center = new JPanel(new BorderLayout(0, ui(8)));
    center.setOpaque(false);
    center.add(actionGrid, BorderLayout.NORTH);
    center.add(buildActivityPanel(), BorderLayout.SOUTH);
    center.add(workspace, BorderLayout.CENTER);
    return center;
  }

  private void rebuildActionGrid() {
    if (actionGrid == null) return;
    actionGrid.removeAll();
    actionGrid.setLayout(new GridLayout(developerModeEnabled ? 3 : 2, 2, ui(10), ui(10)));
    actionGrid.add(runEditorButton);
    actionGrid.add(buildAllButton);
    if (developerModeEnabled) {
      actionGrid.add(runTestsButton);
      actionGrid.add(gradleOptionsButton);
    }
    actionGrid.add(buildShortcutsButton);
    actionGrid.add(updateEngineButton);
    actionGrid.revalidate();
    actionGrid.repaint();
  }

  private JPanel buildActivityPanel() {
    activityTitle.setForeground(TEXT_PRIMARY);
    activityTitle.setFont(activityTitle.getFont().deriveFont(Font.BOLD, uiFont(12f)));
    activityDetail.setForeground(TEXT_MUTED);
    activityDetail.setFont(activityDetail.getFont().deriveFont(Font.PLAIN, uiFont(10f)));

    JPanel text = new JPanel(new BorderLayout(ui(10), 0));
    text.setOpaque(false);
    text.add(activityTitle, BorderLayout.WEST);
    text.add(activityDetail, BorderLayout.CENTER);

    JPanel header = new JPanel(new BorderLayout(ui(10), 0));
    header.setOpaque(false);
    header.add(activitySpinner, BorderLayout.WEST);
    header.add(text, BorderLayout.CENTER);

    activitySteps.setSteps(List.of(
        "Choose an action",
        "The hub will show every background stage here."));

    activityPanel.setProgress(0.0);
    activityPanel.setTone(ACCENT_NEUTRAL, false);
    activityPanel.setBackground(PANEL_BG);
    activityPanel.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(8, 10, 8, 12)));
    activityPanel.add(header, BorderLayout.NORTH);
    processHistory.setBackground(PANEL_BG);
    processHistory.setForeground(TEXT_SOFT);
    processHistory.setFont(activityDetail.getFont());
    processHistory.setFixedCellHeight(ui(20));
    JScrollPane historyScroll = new JScrollPane(processHistory);
    historyScroll.setBorder(BorderFactory.createEmptyBorder());
    styleScrollBar(historyScroll.getVerticalScrollBar());
    styleScrollBar(historyScroll.getHorizontalScrollBar());
    activityViews.add(activitySteps, "steps");
    activityViews.add(historyScroll, "history");
    activityPanel.add(activityViews, BorderLayout.CENTER);
    activityPanel.setPreferredSize(new Dimension(0, ui(118)));
    activityPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(118)));
    return activityPanel;
  }

  private JPanel buildFooter() {
    JPanel footer = new GradientPanel(new GridBagLayout(), PANEL_BG_TOP, BG_TOP);
    footer.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_NEUTRAL),
        uiPadding(3, 8, 3, 8)));

    statusLabel.setForeground(TEXT_SOFT);
    statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, uiFont(11f)));

    footerBranchLabel.setText(EngineCheckout.resolveBranch(projectRoot));
    footerBranchLabel.setForeground(TEXT_SOFT);
    footerBranchLabel.setFont(footerBranchLabel.getFont().deriveFont(Font.BOLD, uiFont(11f)));

    footerRootLabel.setText(projectRoot.getFileName() == null ? projectRoot.toString() : projectRoot.getFileName().toString());
    footerRootLabel.setToolTipText(projectRoot.toString());
    footerRootLabel.setForeground(TEXT_SOFT);
    footerRootLabel.setFont(footerRootLabel.getFont().deriveFont(Font.BOLD, uiFont(11f)));

    footerModeLabel.setForeground(TEXT_SOFT);
    footerModeLabel.setFont(footerModeLabel.getFont().deriveFont(Font.BOLD, uiFont(11f)));

    JLabel javaLabel = footerLabel("Java " + javaFeatureVersion(), TEXT_SOFT);
    JLabel version = footerLabel(HubVersion.VERSION, TEXT_SOFT);

    FlatButton cancel = new FlatButton("Cancel",
        uiIcon(CommandIcon.Kind.CANCEL, 18), ACCENT_ERROR);
    cancel.addActionListener(e -> cancelRunning());

    FlatButton quit = new FlatButton("Quit",
        uiIcon(CommandIcon.Kind.QUIT, 18), null);
    quit.addActionListener(e -> confirmAndExit());

    FlatButton more = new FlatButton("More",
        uiIcon(CommandIcon.Kind.MORE, 18), null);
    more.addActionListener(e -> showFooterMenu(more));

    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(6), 0));
    right.setOpaque(false);
    right.add(more);
    right.add(cancel);
    right.add(quit);
    right.setMinimumSize(right.getPreferredSize());

    JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, ui(8), 0));
    left.setOpaque(false);
    left.add(footerItem("Hub", statusLabel));
    left.add(footerDivider());
    left.add(footerItem("Branch", footerBranchLabel));
    left.add(footerDivider());
    left.add(footerItem("Root", footerRootLabel));
    left.add(footerDivider());
    left.add(footerItem("Mode", footerModeLabel));
    left.add(footerDivider());
    left.add(footerItem("Java", javaLabel));
    left.add(footerDivider());
    left.add(footerItem("Version", version));
    left.setMinimumSize(new Dimension(0, left.getPreferredSize().height));

    GridBagConstraints leftConstraints = new GridBagConstraints();
    leftConstraints.gridx = 0;
    leftConstraints.gridy = 0;
    leftConstraints.weightx = 1.0;
    leftConstraints.fill = GridBagConstraints.HORIZONTAL;
    leftConstraints.anchor = GridBagConstraints.WEST;
    footer.add(left, leftConstraints);

    GridBagConstraints rightConstraints = new GridBagConstraints();
    rightConstraints.gridx = 1;
    rightConstraints.gridy = 0;
    rightConstraints.weightx = 0.0;
    rightConstraints.fill = GridBagConstraints.NONE;
    rightConstraints.anchor = GridBagConstraints.EAST;
    footer.add(right, rightConstraints);
    installFooterPopup(footer);
    installFooterPopup(left);
    installFooterPopup(right);
    return footer;
  }

  private void showFooterMenu(Component invoker) {
    JPopupMenu menu = buildFooterMenu();
    menu.show(invoker, 0, -menu.getPreferredSize().height);
  }

  private void installFooterPopup(JComponent component) {
    component.setComponentPopupMenu(buildFooterMenu());
  }

  private JPopupMenu buildFooterMenu() {
    JPopupMenu menu = new JPopupMenu() {
      @Override
      public void show(Component invoker, int x, int y) {
        populateFooterMenu(this);
        super.show(invoker, x, y);
      }
    };
    populateFooterMenu(menu);
    return menu;
  }

  private void populateFooterMenu(JPopupMenu menu) {
    boolean busy = runningProcess.get() != null;
    menu.removeAll();
    menu.setBackground(PANEL_BG);
    menu.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(ui(2), ui(1), ui(1), ui(1), ACCENT_TOOLS.darker()),
        uiPadding(4, 3, 4, 3)));
    menu.add(menuStatusCard(
        busy ? "Background task active" : "Engine Hub ready",
        busy ? HubText.firstNonBlank(activeStepLabel, "Working") : compactMenuPath(projectRoot),
        ACCENT_TOOLS));
    menu.addSeparator();
    menu.add(popupItem(
        "Run Editor",
        "Launch the JVN editor from this workspace.",
        CommandIcon.Kind.PLAY,
        ACCENT_TOOLS,
        !busy,
        () -> clickIfAvailable(runEditorButton)));
    menu.add(popupItem(
        "Build All",
        "Run the complete workspace build.",
        CommandIcon.Kind.BUILD,
        ACCENT_GREEN,
        !busy,
        () -> clickIfAvailable(buildAllButton)));
    menu.addSeparator();
    menu.add(popupItem(
        "Update Engine",
        "Update this checkout from the stable branch.",
        CommandIcon.Kind.REFRESH,
        ACCENT_MAINTENANCE,
        !busy,
        this::updateEngine));
    menu.add(popupItem(
        "Diagnostics",
        "Run the Hub health report.",
        CommandIcon.Kind.DIAGNOSTICS,
        ACCENT_TOOLS,
        true,
        this::showDiagnosticsReport));
    menu.add(popupItem(
        "Documentation Website",
        "Open the public JVN documentation.",
        CommandIcon.Kind.DOCUMENTATION,
        TEXT_SOFT,
        true,
        this::openDocumentationWebsite));
    menu.addSeparator();
    menu.add(popupItem(
        "Reveal Engine Root",
        "Open the active checkout in the system file manager.",
        CommandIcon.Kind.ABOUT,
        TEXT_SOFT,
        true,
        this::revealEngineRoot));
    menu.add(popupItem(
        "Copy Engine Root Path",
        "Copy the active checkout path.",
        CommandIcon.Kind.CHECK,
        TEXT_SOFT,
        true,
        this::copyEngineRootPath));
    menu.addSeparator();
    menu.add(popupItem(
        "Cancel Running Task",
        busy ? "Stop the active Hub-managed process." : "No Hub-managed process is running.",
        CommandIcon.Kind.STOP,
        ACCENT_ERROR,
        busy,
        this::cancelRunning));
    menu.add(popupItem(
        "Quit Hub",
        "Close the Engine Hub after confirming any active task.",
        CommandIcon.Kind.CLOSE,
        TEXT_SOFT,
        true,
        this::confirmAndExit));
  }

  private JMenuItem popupItem(
      String label,
      String tooltip,
      CommandIcon.Kind iconKind,
      Color accent,
      boolean enabled,
      Runnable action) {
    JMenuItem item = hubMenuItem(label, tooltip, iconKind, accent, action);
    item.setEnabled(enabled);
    return item;
  }

  private void clickIfAvailable(AbstractButton button) {
    if (button == null || !button.isEnabled()) return;
    button.doClick();
  }

  private void revealEngineRoot() {
    try {
      java.awt.Desktop.getDesktop().open(projectRoot.toFile());
      setStatus("Opened engine root", ACCENT_NEUTRAL);
    } catch (Exception e) {
      setStatus("Could not open engine root", ACCENT_ERROR);
      setActivity("Reveal failed", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), false, ACCENT_ERROR);
    }
  }

  private void revealHubFolder(String label, Path folder) {
    try {
      Files.createDirectories(folder);
      java.awt.Desktop.getDesktop().open(folder.toFile());
      setStatus("Opened Hub " + label, ACCENT_NEUTRAL);
    } catch (Exception e) {
      setStatus("Could not open Hub " + label, ACCENT_ERROR);
      setActivity("Open folder failed", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), false, ACCENT_ERROR);
    }
  }

  private void copyEngineRootPath() {
    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(projectRoot.toString()), null);
    setStatus("Copied engine root path", ACCENT_NEUTRAL);
  }

  private void copyCurrentBranch() {
    String branch = EngineCheckout.resolveBranch(projectRoot);
    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(branch), null);
    setStatus("Copied branch " + branch, ACCENT_NEUTRAL);
  }

  private static JPanel footerItem(String caption, JLabel value) {
    JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, ui(4), 0));
    item.setOpaque(false);
    JLabel cap = footerLabel(caption + ":", TEXT_MUTED);
    item.add(cap);
    item.add(value);
    return item;
  }

  private static JLabel footerLabel(String text, Color color) {
    JLabel label = new JLabel(text == null || text.isBlank() ? "--" : text);
    label.setForeground(color != null ? color : TEXT_SOFT);
    label.setFont(label.getFont().deriveFont(Font.BOLD, uiFont(11f)));
    return label;
  }

  private static JComponent footerDivider() {
    JPanel divider = new JPanel();
    divider.setBackground(Color.decode("#353535"));
    divider.setPreferredSize(uiDimension(1, 14));
    divider.setMaximumSize(uiDimension(1, 14));
    return divider;
  }

  private void refreshFooterMode() {
    String mode;
    Color color;
    if (developerModeEnabled && safeModeEnabled) {
      mode = "Dev + Safe";
      color = ACCENT_SAFE;
    } else if (developerModeEnabled) {
      mode = "Developer";
      color = ACCENT_DEV;
    } else if (safeModeEnabled) {
      mode = "Safe";
      color = ACCENT_SAFE;
    } else {
      mode = "Standard";
      color = TEXT_SOFT;
    }
    footerModeLabel.setText(mode);
    footerModeLabel.setForeground(color);
  }

  private static String javaFeatureVersion() {
    String version = System.getProperty("java.version", "");
    if (version.isBlank()) return "--";
    if (version.startsWith("1.")) {
      int next = version.indexOf('.', 2);
      return next > 0 ? version.substring(2, next) : version.substring(2);
    }
    int dot = version.indexOf('.');
    int dash = version.indexOf('-');
    int end = dot > 0 ? dot : (dash > 0 ? dash : version.length());
    return version.substring(0, end);
  }

  private void setSafeModeEnabled(boolean enabled) {
    safeModeEnabled = enabled;
    if (safeModeButton != null) safeModeButton.setSafeModeEnabled(enabled);
    refreshFooterMode();
    String title = enabled ? "Safe Mode enabled" : "Safe Mode disabled";
    String detail = enabled
        ? "Editor-side launches use safe-mode flags. Update Engine uses guarded Git recovery."
        : "Editor-side launches use the standard engine startup path. Update Engine uses the normal Git update path.";
    setStatus(title, enabled ? ACCENT_SAFE : TEXT_SOFT);
    setActivity(title, detail, false, enabled ? ACCENT_SAFE : TEXT_MUTED);
    refreshModeMenus();
  }

  private void setDeveloperModeEnabled(boolean enabled) {
    developerModeEnabled = enabled;
    if (developerModeButton != null) developerModeButton.setDeveloperModeEnabled(enabled);
    rebuildActionGrid();
    refreshFooterMode();
    String title = enabled ? "Developer Mode enabled" : "Developer Mode disabled";
    String detail = enabled
        ? "Run Tests is visible and editor-side launches receive developer-mode flags."
        : "Developer-only actions are hidden from the main hub controls.";
    setStatus(title, enabled ? ACCENT_DEV : TEXT_SOFT);
    setActivity(title, detail, false, enabled ? ACCENT_DEV : TEXT_MUTED);
    refreshModeMenus();
  }

  private void setRenderPipelineMode(RenderPipelineSettings.Mode requestedMode) {
    RenderPipelineSettings.Mode mode = requestedMode == null
        ? RenderPipelineSettings.Mode.AUTO
        : requestedMode;
    try {
      RenderPipelineSettings.save(renderPipelinePreferencesFile, mode);
      renderPipelineMode = mode;
      appendLog("[hub] render pipeline set to " + mode.displayName()
          + " (" + mode.backendOrder(System.getProperty("os.name", "")) + ").");
      setStatus("Render Pipeline: " + mode.displayName(), ACCENT_RENDER);
      setActivity(
          "Render pipeline updated",
          "Applies to the next editor, preview, launcher, and game-runtime process.",
          false,
          ACCENT_RENDER);
    } catch (IOException error) {
      appendLog("[hub] could not save render pipeline: " + error.getMessage());
      setStatus("Could not save Render Pipeline", ACCENT_ERROR);
      setActivity(
          "Render pipeline unchanged",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(),
          false,
          ACCENT_ERROR);
    }
    refreshModeMenus();
  }

  private void setRenderPipelineOptions(
      RenderPipelineSettings.Options requestedOptions,
      String changedSetting) {
    RenderPipelineSettings.Options options = requestedOptions == null
        ? RenderPipelineSettings.Options.defaults()
        : requestedOptions;
    try {
      RenderPipelineSettings.saveOptions(renderPipelineTuningFile, options);
      renderPipelineOptions = options;
      String label = HubText.firstNonBlank(changedSetting, "Rendering option");
      appendLog("[hub] render tuning updated: " + label + ".");
      setStatus(label + " updated", ACCENT_RENDER);
      setActivity(
          "Render tuning updated",
          "The change applies when the next JVN process starts.",
          false,
          ACCENT_RENDER);
    } catch (IOException error) {
      appendLog("[hub] could not save render tuning: " + error.getMessage());
      setStatus("Could not save render tuning", ACCENT_ERROR);
      setActivity(
          "Render tuning unchanged",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(),
          false,
          ACCENT_ERROR);
    }
    refreshModeMenus();
  }

  private void disableRenderDiagnostics() {
    RenderPipelineSettings.Options current = renderPipelineOptions;
    RenderPipelineSettings.Options quiet = current
        .withVerbose(false)
        .withShowDirtyRegions(false)
        .withShowOverdraw(false)
        .withPrintRenderGraph(false);
    setRenderPipelineOptions(quiet, "Render diagnostics");
  }

  private void resetRenderPipelineDefaults() {
    try {
      RenderPipelineSettings.Mode mode = RenderPipelineSettings.Mode.AUTO;
      RenderPipelineSettings.Options options = RenderPipelineSettings.Options.defaults();
      RenderPipelineSettings.save(renderPipelinePreferencesFile, mode);
      RenderPipelineSettings.saveOptions(renderPipelineTuningFile, options);
      renderPipelineMode = mode;
      renderPipelineOptions = options;
      appendLog("[hub] Render Pipeline reset to adaptive JavaFX defaults.");
      setStatus("Render Pipeline defaults restored", ACCENT_RENDER);
      setActivity(
          "Rendering defaults restored",
          "Adaptive selection and safe JavaFX performance defaults apply on the next launch.",
          false,
          ACCENT_RENDER);
    } catch (IOException error) {
      appendLog("[hub] could not reset Render Pipeline: " + error.getMessage());
      setStatus("Could not reset Render Pipeline", ACCENT_ERROR);
      setActivity(
          "Render Pipeline reset failed",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(),
          false,
          ACCENT_ERROR);
    }
    refreshModeMenus();
  }

  private void showRenderPipelineReport() {
    setStatus("Inspecting render stack", ACCENT_RENDER);
    setActivity(
        "Inspecting render stack",
        "Checking display and JavaFX launch configuration.",
        true,
        ACCENT_RENDER);
    setButtonsEnabled(false);
    RenderPipelineSettings.Mode selectedMode = renderPipelineMode;
    RenderPipelineSettings.Options selectedOptions = renderPipelineOptions;

    new SwingWorker<List<HealthCheck>, Void>() {
      @Override protected List<HealthCheck> doInBackground() {
        return buildRenderPipelineReport(selectedMode, selectedOptions);
      }

      @Override protected void done() {
        setButtonsEnabled(true);
        List<HealthCheck> report;
        try {
          report = get();
        } catch (Exception error) {
          report = List.of(new HealthCheck(
              CheckStatus.FAIL,
              "Render stack inspection",
              "The rendering report could not be completed.",
              error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()));
        }
        setStatus("Render stack report ready", ACCENT_RENDER);
        setActivity(
            "Render stack inspected",
            selectedMode.displayName() + " is selected for the next launch.",
            false,
            ACCENT_RENDER);
        showReportDialog(
            "Render Pipeline / Render Stack",
            report,
            selectedMode.displayName() + " · next process launch");
      }
    }.execute();
  }

  private List<HealthCheck> buildRenderPipelineReport(
      RenderPipelineSettings.Mode mode,
      RenderPipelineSettings.Options options) {
    RenderPipelineSettings.Mode selected = mode == null
        ? RenderPipelineSettings.Mode.AUTO
        : mode;
    RenderPipelineSettings.Options tuning = options == null
        ? RenderPipelineSettings.Options.defaults()
        : options;
    List<HealthCheck> report = new ArrayList<>();
    report.add(new HealthCheck(
        CheckStatus.INFO,
        "Launch profile",
        selected.displayName(),
        selected.description() + " Changes take effect when a new JVN process starts."));
    report.add(new HealthCheck(
        selected == RenderPipelineSettings.Mode.SOFTWARE ? CheckStatus.INFO : CheckStatus.PASS,
        "JavaFX backend order",
        selected.backendOrder(System.getProperty("os.name", "")),
        selected == RenderPipelineSettings.Mode.HARDWARE
            ? "Hardware acceleration is preferred; the software backend remains available if GPU initialization fails."
            : selected == RenderPipelineSettings.Mode.SOFTWARE
                ? "Hardware rendering is intentionally disabled for compatibility diagnostics."
                : "JavaFX selects its platform default and may fall back when required."));
    report.add(new HealthCheck(
        tuning.vsync() ? CheckStatus.PASS : CheckStatus.INFO,
        "Frame presentation",
        tuning.vsync() ? "Display synchronization enabled" : "Display synchronization disabled",
        "Prism VSync is applied before the JavaFX toolkit initializes."));
    report.add(new HealthCheck(
        tuning.dirtyRegions() && tuning.occlusionCulling() ? CheckStatus.PASS : CheckStatus.INFO,
        "Scene repaint optimization",
        "Dirty regions " + (tuning.dirtyRegions() ? "enabled" : "disabled")
            + " · occlusion culling " + (tuning.occlusionCulling() ? "enabled" : "disabled"),
        "Shape cache: " + tuning.shapeCache().displayName() + "."));
    report.add(new HealthCheck(
        tuning.diagnosticsEnabled() ? CheckStatus.WARN : CheckStatus.PASS,
        "Render diagnostics",
        tuning.diagnosticsEnabled() ? "One or more diagnostic probes are enabled" : "Disabled",
        "Verbose startup=" + tuning.verbose()
            + "; dirty-region overlay=" + tuning.showDirtyRegions()
            + "; overdraw overlay=" + tuning.showOverdraw()
            + "; render-graph logging=" + tuning.printRenderGraph()
            + (tuning.diagnosticsEnabled()
                ? ". Diagnostic overlays and logging may reduce performance."
                : ".")));

    report.add(new HealthCheck(CheckStatus.INFO, "Editor preview budget",
        RenderPipelineSettings.previewBudgetSummary(tuning),
        "Applies to docked, detached, and fullscreen editor previews. Lower caps reduce draw work; game runtime timing is unchanged."));
    report.add(displayDeviceCheck());
    report.add(new HealthCheck(
        CheckStatus.INFO,
        "Desktop graphics session",
        renderSessionSummary(),
        "OS=" + HubText.firstNonBlank(System.getProperty("os.name"), "unknown")
            + "; arch=" + HubText.firstNonBlank(System.getProperty("os.arch"), "unknown")));

    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("linux")) {
      report.add(new HealthCheck(
          tuning.linuxGlxRecovery() ? CheckStatus.PASS : CheckStatus.INFO,
          "Managed GLX recovery",
          tuning.linuxGlxRecovery() ? "Enabled" : "Disabled",
              "When enabled, JVN retries a broken default GLX provider with Mesa."));
      report.add(linuxOpenGlCheck());
      if (selected == RenderPipelineSettings.Mode.HARDWARE) {
        report.add(linuxDiscreteGpuLaunchCheck());
      }
    }

    report.add(new HealthCheck(
        CheckStatus.INFO,
        "Shared process scope",
        "Editor, previews, launcher, and game runtime",
        "The Hub persists graphics.mode and explicitly forwards JVN_GRAPHICS_MODE to managed launches."));
    report.add(new HealthCheck(
        renderSettingsWritable() ? CheckStatus.PASS : CheckStatus.WARN,
        "Render Pipeline settings",
        renderPipelineTuningFile.toAbsolutePath().toString(),
        "Profile: graphics.mode=" + selected.id()
            + " in " + renderPipelinePreferencesFile.toAbsolutePath()));
    return List.copyOf(report);
  }

  private boolean renderSettingsWritable() {
    Path folder = renderPipelineTuningFile.toAbsolutePath().getParent();
    if (folder == null) return false;
    if (Files.isDirectory(folder)) return Files.isWritable(folder);
    Path parent = folder.getParent();
    return parent != null && Files.isDirectory(parent) && Files.isWritable(parent);
  }

  private HealthCheck displayDeviceCheck() {
    if (GraphicsEnvironment.isHeadless()) {
      return new HealthCheck(
          CheckStatus.WARN,
          "Display device",
          "No desktop display is available to the Hub.",
          "The editor needs a graphical desktop session to initialize JavaFX rendering.");
    }
    try {
      GraphicsDevice device = GraphicsEnvironment
          .getLocalGraphicsEnvironment()
          .getDefaultScreenDevice();
      GraphicsConfiguration configuration = device.getDefaultConfiguration();
      Rectangle bounds = configuration.getBounds();
      java.awt.ImageCapabilities capabilities = configuration.getImageCapabilities();
      return new HealthCheck(
          capabilities.isAccelerated() ? CheckStatus.PASS : CheckStatus.INFO,
          "Hub display device",
          HubText.firstNonBlank(device.getIDstring(), "Default display"),
          bounds.width + "x" + bounds.height
              + "; color depth=" + configuration.getColorModel().getPixelSize()
              + " bit; AWT accelerated images=" + capabilities.isAccelerated()
              + ". JavaFX confirms its own active backend after launch.");
    } catch (Exception error) {
      return new HealthCheck(
          CheckStatus.WARN,
          "Display device",
          "Display capabilities could not be queried.",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
    }
  }

  private String renderSessionSummary() {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (!os.contains("linux")) return HubText.firstNonBlank(System.getProperty("os.name"), "Desktop session");
    String session = HubText.firstNonBlank(System.getenv("XDG_SESSION_TYPE"), "unknown");
    String wayland = HubText.firstNonBlank(System.getenv("WAYLAND_DISPLAY"), "not set");
    String x11 = HubText.firstNonBlank(System.getenv("DISPLAY"), "not set");
    return session + " · WAYLAND_DISPLAY=" + wayland + " · DISPLAY=" + x11;
  }

  private HealthCheck linuxOpenGlCheck() {
    if (!HubCommands.commandExists("glxinfo")) {
      return new HealthCheck(
          CheckStatus.INFO,
          "Linux OpenGL probe",
          "glxinfo is not installed; the launcher's automatic fallback remains available.",
          "Install mesa-utils to include the active OpenGL vendor and renderer in this report.");
    }
    if (HubText.firstNonBlank(System.getenv("DISPLAY"), "").isBlank()) {
      return new HealthCheck(
          CheckStatus.INFO,
          "Linux OpenGL probe",
          "No X11 DISPLAY is available for glxinfo.",
          "A native Wayland session may still provide a working JavaFX hardware pipeline.");
    }
    CommandResult result = HubCommands.runLocalCommand(projectRoot, List.of("glxinfo", "-B"), 6);
    if (result.exitCode() != 0) {
      CommandResult mesa = HubCommands.commandExists("env")
          ? HubCommands.runLocalCommand(projectRoot, 
              List.of("env", "__GLX_VENDOR_LIBRARY_NAME=mesa", "glxinfo", "-B"),
              6)
          : new CommandResult(-1, "env command not found");
      if (mesa.exitCode() == 0) {
        return new HealthCheck(
            CheckStatus.PASS,
            "Linux OpenGL recovery",
            "Default GLX failed, but the Mesa GPU provider is available.",
            "Mesa can be selected by the managed GLX recovery option.\n"
                + summarizeOpenGlProbe(mesa.output()));
      }
      return new HealthCheck(
          CheckStatus.WARN,
          "Linux OpenGL probe",
          "Neither the default nor Mesa GLX provider initialized.",
          "Default: " + HubText.compactMessage(result.output())
              + "\nMesa: " + HubText.compactMessage(mesa.output()));
    }
    return new HealthCheck(
        CheckStatus.PASS,
        "Linux OpenGL probe",
        "Direct OpenGL initialization succeeded.",
        summarizeOpenGlProbe(result.output()));
  }

  private HealthCheck linuxDiscreteGpuLaunchCheck() {
    Path launcher = projectRoot.resolve("scripts").resolve("launch-app.sh");
    if (!Files.isExecutable(launcher) || !HubCommands.commandExists("env")) {
      return new HealthCheck(
          CheckStatus.INFO,
          "Linux discrete-GPU launch probe",
          "The managed launch probe is unavailable.",
          "Expected executable: " + launcher.toAbsolutePath());
    }
    CommandResult result = HubCommands.runLocalCommand(projectRoot, 
        List.of(
            "env",
            RenderPipelineSettings.GRAPHICS_MODE_ENVIRONMENT + "=hardware",
            launcher.toString(),
            "runtime",
            "--gpu-info"),
        8);
    String detail = result.output() == null ? "" : result.output().trim();
    if (result.exitCode() != 0) {
      return new HealthCheck(
          CheckStatus.WARN,
          "Linux discrete-GPU launch probe",
          "The GPU preference probe did not complete.",
          detail.isBlank() ? "Exit code " + result.exitCode() : detail);
    }
    boolean rendererReported = detail.toLowerCase(Locale.ROOT).contains("renderer=");
    return new HealthCheck(
        rendererReported ? CheckStatus.PASS : CheckStatus.INFO,
        "Linux discrete-GPU launch probe",
        rendererReported ? "The managed launch resolved an OpenGL adapter." : "Adapter selection was requested.",
        detail.isBlank()
            ? "No OpenGL renderer was reported; install mesa-demos or the distribution's glxinfo package."
            : detail);
  }

  private static String summarizeOpenGlProbe(String output) {
    if (output == null || output.isBlank()) return "glxinfo -B completed successfully.";
    List<String> lines = output.lines()
        .map(String::trim)
        .filter(line -> {
          String lower = line.toLowerCase(Locale.ROOT);
          return lower.startsWith("direct rendering:")
              || lower.startsWith("accelerated:")
              || lower.startsWith("opengl vendor string:")
              || lower.startsWith("opengl renderer string:")
              || lower.startsWith("opengl core profile version string:")
              || lower.startsWith("opengl version string:");
        })
        .limit(6)
        .toList();
    return lines.isEmpty() ? "glxinfo -B completed successfully." : String.join("\n", lines);
  }

  private String renderPipelineSummary() {
    RenderPipelineSettings.Mode mode = renderPipelineMode;
    RenderPipelineSettings.Options tuning = renderPipelineOptions;
    return String.join("\n",
        "JVN Render Pipeline", renderSession.report(),
        "Next launch",
        "Profile: " + mode.displayName() + " (" + mode.id() + ")",
        "Backend order: " + mode.backendOrder(System.getProperty("os.name", "")),
        "Preview budget: " + RenderPipelineSettings.previewBudgetSummary(tuning),
        "VSync: " + tuning.vsync(),
        "Dirty regions: " + tuning.dirtyRegions(),
        "Occlusion culling: " + tuning.occlusionCulling(),
        "Shape cache: " + tuning.shapeCache().displayName(),
        "Diagnostics: " + (tuning.diagnosticsEnabled() ? "enabled" : "disabled"),
        "Linux GLX recovery: " + tuning.linuxGlxRecovery(),
        "Scope: editor, previews, launcher, and game runtime",
        "Desktop session: " + renderSessionSummary(),
        "OS: " + HubText.firstNonBlank(System.getProperty("os.name"), "unknown")
            + " " + HubText.firstNonBlank(System.getProperty("os.arch"), "unknown"),
        "Java: " + HubText.firstNonBlank(System.getProperty("java.version"), "unknown"),
        "Profile preferences: " + renderPipelinePreferencesFile.toAbsolutePath(),
        "Tuning preferences: " + renderPipelineTuningFile.toAbsolutePath(),
        "Applies on next process launch: yes");
  }

  private void copyRenderPipelineSummary() {
    String summary = renderPipelineSummary();
    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary), null);
    setStatus("Copied render stack summary", ACCENT_RENDER);
    setActivity(
        "Render stack summary copied",
        "Ready to paste into a performance report.",
        false,
        ACCENT_RENDER);
  }

  private void showRenderGraphViewer() {
    JDialog openViewer = renderGraphViewer.get();
    if (openViewer != null && openViewer.isDisplayable()) {
      openViewer.setVisible(true);
      openViewer.toFront();
      openViewer.requestFocus();
      return;
    }

    JDialog dialog = new JDialog(frame, "Render Graph Viewer", false);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    renderGraphViewer.set(dialog);

    JPanel root = new JPanel(new BorderLayout(0, ui(12)));
    root.setBackground(BG);
    root.setBorder(uiPadding(14, 14, 14, 14));
    root.add(dialogHeader(
        "Render Graph Viewer",
        "Latest detailed JavaFX slow-pulse tree from a Hub-managed launch."), BorderLayout.NORTH);

    JLabel captureStatus = new JLabel("Waiting for capture state...");
    captureStatus.setForeground(ACCENT_RENDER);
    captureStatus.setFont(captureStatus.getFont().deriveFont(Font.BOLD, uiFont(10.5f)));
    captureStatus.setBorder(uiPadding(0, 2, 5, 2));

    JTextArea graphArea = new JTextArea();
    graphArea.setEditable(false);
    graphArea.setLineWrap(false);
    graphArea.setWrapStyleWord(false);
    graphArea.setBackground(PRESSED_BG);
    graphArea.setForeground(LOG_TEXT);
    graphArea.setCaretColor(ACCENT_RENDER);
    graphArea.setSelectionColor(new Color(83, 54, 108));
    graphArea.setSelectedTextColor(TEXT_PRIMARY);
    graphArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, Math.round(uiFont(10.5f))));
    graphArea.setBorder(uiPadding(10, 12, 10, 12));

    JScrollPane scroll = new JScrollPane(graphArea);
    scroll.setBorder(BorderFactory.createLineBorder(ACCENT_RENDER.darker()));
    scroll.getViewport().setBackground(PRESSED_BG);
    styleScrollBar(scroll.getVerticalScrollBar());
    styleScrollBar(scroll.getHorizontalScrollBar());

    JPanel graphPanel = new JPanel(new BorderLayout());
    graphPanel.setOpaque(false);
    graphPanel.add(captureStatus, BorderLayout.NORTH);
    graphPanel.add(scroll, BorderLayout.CENTER);
    root.add(graphPanel, BorderLayout.CENTER);

    JCheckBox captureToggle = optionCheckBox(
        "Capture slow-pulse render trees on the next launch",
        "Requests Prism render-graph output without forcing JavaFX's unstable internal PulseLogger.",
        renderPipelineOptions.printRenderGraph());
    captureToggle.addActionListener(e -> setRenderPipelineOptions(
        renderPipelineOptions.withPrintRenderGraph(captureToggle.isSelected()),
        "Render-graph capture"));

    FlatButton launch = new FlatButton(
        "Launch Editor",
        uiIcon(CommandIcon.Kind.PLAY, 14),
        ACCENT_RENDER);
    launch.setToolTipText("Launch the editor with the current Render Pipeline settings.");
    launch.addActionListener(e -> clickIfAvailable(runEditorButton));

    FlatButton copy = new FlatButton(
        "Copy Graph",
        uiIcon(CommandIcon.Kind.CHECK, 14),
        TEXT_SOFT);
    copy.addActionListener(e -> {
      String graph = renderGraphCapture.snapshot().graph();
      if (graph.isBlank()) return;
      Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(graph), null);
      setStatus("Copied render graph", ACCENT_RENDER);
    });

    FlatButton clear = new FlatButton(
        "Clear",
        uiIcon(CommandIcon.Kind.CLOSE, 14),
        TEXT_SOFT);
    clear.addActionListener(e -> renderGraphCapture.clear());

    FlatButton close = new FlatButton(
        "Close",
        uiIcon(CommandIcon.Kind.CLOSE, 14),
        TEXT_PRIMARY);
    close.addActionListener(e -> dialog.dispose());

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(7), 0));
    actions.setOpaque(false);
    actions.add(launch);
    actions.add(copy);
    actions.add(clear);
    actions.add(close);

    JPanel footer = new JPanel(new BorderLayout(0, ui(7)));
    footer.setOpaque(false);
    footer.add(captureToggle, BorderLayout.NORTH);
    footer.add(actions, BorderLayout.SOUTH);
    root.add(footer, BorderLayout.SOUTH);

    long[] shownRevision = {-1L};
    boolean[] shownPreference = {!renderPipelineOptions.printRenderGraph()};
    Runnable refresh = () -> {
      RenderGraphCapture.Snapshot snapshot = renderGraphCapture.snapshot();
      boolean preference = renderPipelineOptions.printRenderGraph();
      if (snapshot.revision() != shownRevision[0] || preference != shownPreference[0]) {
        shownRevision[0] = snapshot.revision();
        shownPreference[0] = preference;
        captureToggle.setSelected(preference);
        String text = snapshot.graph().isBlank()
            ? renderGraphEmptyState(preference, snapshot.processRunning(), snapshot.captureEnabled())
            : snapshot.graph();
        graphArea.setText(text);
        graphArea.setCaretPosition(0);
      }
      launch.setEnabled(runningProcess.get() == null);
      copy.setEnabled(!snapshot.graph().isBlank());
      clear.setEnabled(!snapshot.graph().isBlank());
      captureStatus.setText(renderGraphStatus(snapshot, preference));
    };

    javax.swing.Timer refreshTimer = new javax.swing.Timer(240, e -> refresh.run());
    refreshTimer.setCoalesce(true);
    dialog.addWindowListener(new WindowAdapter() {
      @Override
      public void windowClosed(WindowEvent event) {
        refreshTimer.stop();
        renderGraphViewer.compareAndSet(dialog, null);
      }
    });

    dialog.setContentPane(root);
    dialog.setMinimumSize(uiDimension(650, 420));
    dialog.setSize(uiDimension(760, 500));
    dialog.setLocationRelativeTo(frame);
    refresh.run();
    refreshTimer.start();
    dialog.setVisible(true);
  }

  private static String renderGraphEmptyState(
      boolean preferenceEnabled,
      boolean processRunning,
      boolean launchCaptureEnabled) {
    if (!preferenceEnabled) {
      return "No render graph captured.\n\n"
          + "Enable capture below, launch the editor or a game from the Hub, then interact with "
          + "the UI. Detailed graphs are emitted for slow JavaFX pulses.";
    }
    if (processRunning && !launchCaptureEnabled) {
      return "Capture was enabled after this process started.\n\n"
          + "JavaFX diagnostics are startup-only; relaunch the editor or game to collect a graph.";
    }
    if (processRunning) {
      return "Listening for a detailed render graph...\n\n"
          + "Interact with the running JavaFX UI. The latest slow-pulse tree will appear here.";
    }
    return "Render-graph capture is ready.\n\n"
        + "Launch the editor or a game from the Hub, then interact with its UI.";
  }

  private static String renderGraphStatus(
      RenderGraphCapture.Snapshot snapshot,
      boolean preferenceEnabled) {
    if (snapshot.processRunning() && snapshot.captureEnabled()) {
      return "● Listening · " + snapshot.session()
          + " · " + snapshot.capturedGraphs() + " graph"
          + (snapshot.capturedGraphs() == 1 ? "" : "s");
    }
    if (!snapshot.graph().isBlank()) {
      return "Latest · " + snapshot.graphSession()
          + " · " + snapshot.capturedGraphs() + " graph"
          + (snapshot.capturedGraphs() == 1 ? "" : "s");
    }
    return preferenceEnabled ? "Ready for the next managed launch" : "Capture disabled";
  }

  private void openRenderPipelinePreferences() {
    try {
      if (!Files.isRegularFile(renderPipelineTuningFile)) {
        RenderPipelineSettings.saveOptions(renderPipelineTuningFile, renderPipelineOptions);
      }
      java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
      if (desktop.isSupported(java.awt.Desktop.Action.EDIT)) {
        desktop.edit(renderPipelineTuningFile.toFile());
      } else {
        desktop.open(renderPipelineTuningFile.toFile());
      }
      setStatus("Opened Render Pipeline settings", ACCENT_RENDER);
    } catch (Exception error) {
      appendLog("[hub] could not open graphics preferences: " + error.getMessage());
      setStatus("Could not open graphics preferences", ACCENT_ERROR);
      setActivity(
          "Open graphics preferences failed",
          error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(),
          false,
          ACCENT_ERROR);
    }
  }

  private void refreshModeMenus() {
    if (dashboard != null && dashboard.isDisplayable()) dashboard.sync(renderPipelineMode, renderPipelineOptions);
    if (!frameConfigured) return;
    frame.setJMenuBar(buildMenuBar());
    frame.revalidate();
    frame.repaint();
  }

  private void showGradleOptionsDialog() {
    JDialog dialog = new JDialog(frame, "Developer Gradle Options", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

    JPanel root = new JPanel(new BorderLayout(0, ui(14)));
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));
    root.add(dialogHeader("Developer Gradle Options", "Applied to hub Gradle actions while Developer Mode is enabled."), BorderLayout.NORTH);

    JCheckBox stacktrace = optionCheckBox("Stacktrace", "Add --stacktrace to failures.", gradleStacktraceEnabled);
    JCheckBox info = optionCheckBox("Info logging", "Add --info for more Gradle output.", gradleInfoLoggingEnabled);
    JCheckBox debug = optionCheckBox("Debug logging", "Add --debug for very verbose Gradle output.", gradleDebugLoggingEnabled);
    JCheckBox offline = optionCheckBox("Offline mode", "Add --offline and avoid network dependency resolution.", gradleOfflineEnabled);
    JCheckBox refresh = optionCheckBox("Refresh dependencies", "Add --refresh-dependencies.", gradleRefreshDependenciesEnabled);
    JCheckBox noBuildCache = optionCheckBox("No build cache", "Add --no-build-cache.", gradleNoBuildCacheEnabled);
    JCheckBox noDaemon = optionCheckBox("No daemon", "Add --no-daemon. Enable only when invoking via ./gradlew :hub:run to avoid nested-daemon conflicts. Leave off for normal hub launches to allow daemon reuse.", gradleNoDaemonEnabled);

    JTextField extraArgs = gradleTextField(gradleExtraArgs);
    extraArgs.setToolTipText("Extra Gradle arguments, for example: --scan -PmyFlag=true");

    JPanel options = new JPanel(new GridBagLayout());
    options.setBackground(PANEL_BG);
    options.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(12, 14, 12, 14)));
    GridBagConstraints gbc = new GridBagConstraints();
    gbc.gridx = 0;
    gbc.weightx = 1.0;
    gbc.fill = GridBagConstraints.HORIZONTAL;
    gbc.anchor = GridBagConstraints.WEST;
    gbc.insets = new java.awt.Insets(0, 0, ui(6), 0);
    int row = 0;
    for (JCheckBox box : List.of(stacktrace, info, debug, offline, refresh, noBuildCache, noDaemon)) {
      gbc.gridy = row++;
      options.add(box, gbc);
    }
    JLabel extraLabel = new JLabel("Extra arguments");
    extraLabel.setForeground(TEXT_MUTED);
    extraLabel.setFont(extraLabel.getFont().deriveFont(Font.BOLD, uiFont(10f)));
    gbc.gridy = row++;
    gbc.insets = new java.awt.Insets(ui(6), 0, ui(5), 0);
    options.add(extraLabel, gbc);
    gbc.gridy = row;
    gbc.insets = new java.awt.Insets(0, 0, 0, 0);
    options.add(extraArgs, gbc);
    root.add(options, BorderLayout.CENTER);

    FlatButton reset = new FlatButton("Reset", null, null);
    reset.addActionListener(e -> {
      gradleStacktraceEnabled = true;
      gradleInfoLoggingEnabled = false;
      gradleDebugLoggingEnabled = false;
      gradleOfflineEnabled = false;
      gradleRefreshDependenciesEnabled = false;
      gradleNoBuildCacheEnabled = false;
      gradleNoDaemonEnabled = false;
      gradleExtraArgs = "";
      dialog.dispose();
      setStatus("Gradle options reset", ACCENT_DEV);
      setActivity("Gradle options reset", describeGradleOptions(), false, ACCENT_DEV);
    });

    FlatButton cancel = new FlatButton("Cancel", null, null);
    cancel.addActionListener(e -> dialog.dispose());

    FlatButton apply = new FlatButton("Apply", uiIcon(CommandIcon.Kind.CHECK, 14), ACCENT_DEV);
    apply.addActionListener(e -> {
      gradleStacktraceEnabled = stacktrace.isSelected();
      gradleInfoLoggingEnabled = info.isSelected();
      gradleDebugLoggingEnabled = debug.isSelected();
      gradleOfflineEnabled = offline.isSelected();
      gradleRefreshDependenciesEnabled = refresh.isSelected() && !offline.isSelected();
      gradleNoBuildCacheEnabled = noBuildCache.isSelected();
      gradleNoDaemonEnabled = noDaemon.isSelected();
      gradleExtraArgs = extraArgs.getText() == null ? "" : extraArgs.getText().trim();
      dialog.dispose();
      setStatus("Gradle options updated", ACCENT_DEV);
      setActivity("Gradle options updated", describeGradleOptions(), false, ACCENT_DEV);
    });

    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(8), 0));
    footer.setOpaque(false);
    footer.add(reset);
    footer.add(cancel);
    footer.add(apply);
    root.add(footer, BorderLayout.SOUTH);

    dialog.setContentPane(root);
    Dimension minimum = uiDimension(620, 430);
    dialog.setMinimumSize(minimum);
    dialog.pack();
    if (dialog.getWidth() < minimum.width || dialog.getHeight() < minimum.height) {
      dialog.setSize(new Dimension(
          Math.max(dialog.getWidth(), minimum.width),
          Math.max(dialog.getHeight(), minimum.height)));
    }
    dialog.setLocationRelativeTo(frame);
    dialog.getRootPane().setDefaultButton(apply);
    dialog.setVisible(true);
  }

  private void showJvmMemorySettingsDialog() {
    JDialog dialog = new JDialog(frame, "JVM Memory Settings", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

    JPanel root = new JPanel(new BorderLayout(0, ui(14)));
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));
    root.add(dialogHeader(
        "JVM Memory Settings",
        "Applied at process startup to Editor, Launcher, previews, and game runtime launches."),
        BorderLayout.NORTH);

    JCheckBox customInitial = optionCheckBox(
        "Set initial heap (-Xms)",
        "Reserve an exact initial Java heap. Automatic is normally best unless startup allocation is known.",
        jvmLaunchSettings.initialHeapMb() > 0);
    JSpinner initialHeap = new JSpinner(new SpinnerNumberModel(
        jvmLaunchSettings.initialHeapMb() > 0 ? jvmLaunchSettings.initialHeapMb() : 512,
        JvmLaunchSettings.MIN_HEAP_MB,
        JvmLaunchSettings.MAX_HEAP_MB,
        128));
    styleHubSpinner(initialHeap, uiDimension(110, 32));
    initialHeap.setEnabled(customInitial.isSelected());
    customInitial.addActionListener(event -> initialHeap.setEnabled(customInitial.isSelected()));

    JCheckBox customMaximum = optionCheckBox(
        "Set maximum heap (-Xmx)",
        "Set the exact Java heap ceiling. This does not include native JavaFX textures or process overhead.",
        jvmLaunchSettings.maxHeapMb() > 0);
    JSpinner maximumHeap = new JSpinner(new SpinnerNumberModel(
        jvmLaunchSettings.maxHeapMb() > 0 ? jvmLaunchSettings.maxHeapMb() : 4096,
        JvmLaunchSettings.MIN_HEAP_MB,
        JvmLaunchSettings.MAX_HEAP_MB,
        128));
    styleHubSpinner(maximumHeap, uiDimension(110, 32));
    maximumHeap.setEnabled(customMaximum.isSelected());
    customMaximum.addActionListener(event -> maximumHeap.setEnabled(customMaximum.isSelected()));

    JComboBox<JvmLaunchSettings.Collector> collector =
        new JComboBox<>(JvmLaunchSettings.Collector.values());
    styleHubComboBox(collector, uiDimension(230, 34));
    collector.setSelectedItem(jvmLaunchSettings.collector());
    collector.setToolTipText("G1 is balanced, ZGC favors low pauses, and Serial minimizes collector overhead for small heaps.");

    JCheckBox heapDump = optionCheckBox(
        "Write heap dump on OutOfMemoryError",
        "Writes an HPROF file under ~/.jvn/heap-dumps for real retained-object diagnosis.",
        jvmLaunchSettings.heapDumpOnOutOfMemory());
    JCheckBox exitOnOom = optionCheckBox(
        "Exit process after OutOfMemoryError",
        "Terminates a corrupted or unusable process promptly after the JVM reports an OOM.",
        jvmLaunchSettings.exitOnOutOfMemory());
    JCheckBox stringDedup = optionCheckBox(
        "Enable string deduplication",
        "Allows G1/ZGC to merge duplicate String backing arrays; useful for text-heavy projects at a small GC cost.",
        jvmLaunchSettings.stringDeduplication());

    JTextField extraArguments = gradleTextField(jvmLaunchSettings.extraJvmArgs());
    extraArguments.setToolTipText(
        "Advanced JVM options. Quotes preserve spaces. Heap, GC, OOM, and deduplication flags belong in the controls above.");

    JPanel options = new JPanel(new GridBagLayout());
    options.setBackground(PANEL_BG);
    options.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(12, 14, 12, 14)));
    GridBagConstraints gbc = new GridBagConstraints();
    gbc.gridx = 0;
    gbc.weightx = 1.0;
    gbc.fill = GridBagConstraints.HORIZONTAL;
    gbc.anchor = GridBagConstraints.WEST;
    gbc.insets = new java.awt.Insets(0, 0, ui(7), 0);
    int row = 0;
    gbc.gridy = row++;
    options.add(memorySpinnerRow(customInitial, initialHeap), gbc);
    gbc.gridy = row++;
    options.add(memorySpinnerRow(customMaximum, maximumHeap), gbc);
    gbc.gridy = row++;
    options.add(labeledJvmControl("Garbage collector", collector), gbc);
    for (JCheckBox checkBox : List.of(heapDump, exitOnOom, stringDedup)) {
      gbc.gridy = row++;
      options.add(checkBox, gbc);
    }
    gbc.gridy = row++;
    gbc.insets = new java.awt.Insets(ui(7), 0, ui(5), 0);
    JLabel extraLabel = new JLabel("Extra JVM arguments (advanced)");
    extraLabel.setForeground(TEXT_MUTED);
    extraLabel.setFont(extraLabel.getFont().deriveFont(Font.BOLD, uiFont(10f)));
    options.add(extraLabel, gbc);
    gbc.gridy = row;
    gbc.insets = new java.awt.Insets(0, 0, 0, 0);
    options.add(extraArguments, gbc);
    root.add(options, BorderLayout.CENTER);

    FlatButton reset = new FlatButton("Reset to JDK Defaults", null, null);
    reset.addActionListener(event -> {
      JvmLaunchSettings defaults = JvmLaunchSettings.defaults();
      customInitial.setSelected(false);
      initialHeap.setEnabled(false);
      initialHeap.setValue(512);
      customMaximum.setSelected(false);
      maximumHeap.setEnabled(false);
      maximumHeap.setValue(4096);
      collector.setSelectedItem(defaults.collector());
      heapDump.setSelected(defaults.heapDumpOnOutOfMemory());
      exitOnOom.setSelected(defaults.exitOnOutOfMemory());
      stringDedup.setSelected(defaults.stringDeduplication());
      extraArguments.setText("");
    });

    FlatButton cancel = new FlatButton("Cancel", null, null);
    cancel.addActionListener(event -> dialog.dispose());

    FlatButton apply = new FlatButton(
        "Apply to Next Launch", uiIcon(CommandIcon.Kind.CHECK, 14), ACCENT_TOOLS);
    apply.addActionListener(event -> {
      JvmLaunchSettings candidate = new JvmLaunchSettings(
          customInitial.isSelected() ? ((Number) initialHeap.getValue()).intValue() : 0,
          customMaximum.isSelected() ? ((Number) maximumHeap.getValue()).intValue() : 0,
          (JvmLaunchSettings.Collector) collector.getSelectedItem(),
          heapDump.isSelected(),
          exitOnOom.isSelected(),
          stringDedup.isSelected(),
          extraArguments.getText());
      Optional<String> validationError = candidate.validationError();
      if (validationError.isPresent()) {
        javax.swing.JOptionPane.showMessageDialog(
            dialog, validationError.get(), "Invalid JVM Settings", javax.swing.JOptionPane.WARNING_MESSAGE);
        return;
      }
      if (!writeJvmLaunchArguments(candidate, true)) return;
      dialog.dispose();
      refreshModeMenus();
      setStatus("JVM memory settings saved", ACCENT_TOOLS);
      setActivity(
          "JVM settings ready for next launch",
          candidate.summary(),
          false,
          ACCENT_TOOLS);
    });

    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(8), 0));
    footer.setOpaque(false);
    footer.add(reset);
    footer.add(cancel);
    footer.add(apply);
    root.add(footer, BorderLayout.SOUTH);

    dialog.setContentPane(root);
    Dimension minimum = uiDimension(680, 560);
    dialog.setMinimumSize(minimum);
    dialog.pack();
    if (dialog.getWidth() < minimum.width || dialog.getHeight() < minimum.height) {
      dialog.setSize(minimum);
    }
    dialog.setLocationRelativeTo(frame);
    dialog.getRootPane().setDefaultButton(apply);
    dialog.setVisible(true);
  }

  private JPanel memorySpinnerRow(JCheckBox checkBox, JSpinner spinner) {
    JPanel row = new JPanel(new BorderLayout(ui(10), 0));
    row.setOpaque(false);
    row.add(checkBox, BorderLayout.CENTER);
    JPanel value = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(6), 0));
    value.setOpaque(false);
    JLabel unit = new JLabel("MiB");
    unit.setForeground(TEXT_MUTED);
    value.add(spinner);
    value.add(unit);
    row.add(value, BorderLayout.EAST);
    return row;
  }

  private JPanel labeledJvmControl(String label, JComponent control) {
    JPanel row = new JPanel(new BorderLayout(ui(10), 0));
    row.setOpaque(false);
    JLabel text = new JLabel(label);
    text.setForeground(TEXT_SOFT);
    row.add(text, BorderLayout.CENTER);
    row.add(control, BorderLayout.EAST);
    return row;
  }

  private boolean writeJvmLaunchArguments(JvmLaunchSettings settings, boolean persistSettings) {
    try {
      if (persistSettings) settings.save(jvmLaunchSettingsFile);
      if (settings.heapDumpOnOutOfMemory()) Files.createDirectories(heapDumpDirectory);
      settings.writeArguments(jvmLaunchArgumentsFile, heapDumpDirectory);
      jvmLaunchSettings = settings;
      return true;
    } catch (IOException | IllegalArgumentException error) {
      if (frame.isShowing()) {
        javax.swing.JOptionPane.showMessageDialog(
            frame,
            "Could not save JVM launch settings:\n" + HubText.exceptionMessage(error),
            "JVM Settings Error",
            javax.swing.JOptionPane.ERROR_MESSAGE);
      }
      return false;
    }
  }

  private Map<String, String> managedApplicationEnvironment(String taskOrApp) {
    String value = taskOrApp == null ? "" : taskOrApp.trim().toLowerCase(Locale.ROOT);
    boolean managedApplication = value.equals("editor")
        || value.equals("launcher")
        || value.equals("runtime")
        || value.equals(":editor:run")
        || value.equals(":editor:runlauncher")
        || value.equals(":runtime:run");
    if (!managedApplication) return Map.of();
    writeJvmLaunchArguments(jvmLaunchSettings, false);
    return Map.of("JVN_APP_JAVA_OPTS_FILE", jvmLaunchArgumentsFile.toAbsolutePath().toString());
  }

  private JCheckBox optionCheckBox(String label, String tooltip, boolean selected) {
    JCheckBox box = new HelpCheckBox(label, selected);
    box.setUI(new BasicCheckBoxUI());
    box.setToolTipText(tooltip);
    box.setOpaque(false);
    box.setForeground(TEXT_SOFT);
    box.setFocusPainted(false);
    Icon stateIcon = CommandIcon.selection(false, ui(16));
    box.setIcon(stateIcon);
    box.setDisabledIcon(stateIcon);
    box.setFont(box.getFont().deriveFont(Font.PLAIN, uiFont(12.5f)));
    box.setBorder(uiPadding(4, 2, 4, 2));
    box.setAlignmentX(Component.LEFT_ALIGNMENT);
    return box;
  }

  private JTextField gradleTextField(String value) {
    JTextField field = new HelpTextField(value == null ? "" : value);
    field.setForeground(TEXT_PRIMARY);
    field.setBackground(BG);
    field.setCaretColor(TEXT_PRIMARY);
    field.setSelectionColor(new Color(60, 110, 160));
    field.setSelectedTextColor(TEXT_PRIMARY);
    field.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(BORDER_NEUTRAL),
        uiPadding(8, 10, 8, 10)));
    Dimension size = uiDimension(560, 38);
    field.setPreferredSize(size);
    field.setMaximumSize(new Dimension(Integer.MAX_VALUE, size.height));
    return field;
  }

  private void showDiagnosticsReport() {
    setStatus("Running health check", ACCENT_NEUTRAL);
    setActivity("Running diagnostics", "Checking local engine setup.", true, ACCENT_NEUTRAL);
    setButtonsEnabled(false);

    new SwingWorker<List<HealthCheck>, Void>() {
      @Override protected List<HealthCheck> doInBackground() {
        return runHealthChecks();
      }

      @Override protected void done() {
        setButtonsEnabled(true);
        List<HealthCheck> checks;
        try {
          checks = get();
        } catch (Exception e) {
          checks = List.of(new HealthCheck(
              CheckStatus.FAIL,
              "Diagnostics",
              "Health check failed to run.",
              e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        long failures = checks.stream().filter(c -> c.status() == CheckStatus.FAIL).count();
        long warnings = checks.stream().filter(c -> c.status() == CheckStatus.WARN).count();
        Color tone = failures > 0 ? ACCENT_ERROR : warnings > 0 ? ACCENT_NEUTRAL : ACCENT_GREEN;
        String title = failures > 0
            ? "Health check found " + failures + " issue" + (failures == 1 ? "" : "s")
            : warnings > 0
                ? "Health check found " + warnings + " warning" + (warnings == 1 ? "" : "s")
                : "Health check passed";
        setStatus(title, tone);
        setActivity(title, "Diagnostics report is ready.", false, tone);
        showReportDialog("Diagnostics / Health Check", checks, healthSummary(checks));
      }
    }.execute();
  }

  private void showModuleInventory() {
    List<String> modules = discoverEngineModules(projectRoot);
    List<HealthCheck> report = modules.stream()
        .map(module -> new HealthCheck(
            CheckStatus.INFO,
            module,
            "JVN engine module",
            projectRoot.resolve("modules").resolve(module).toString()))
        .toList();
    if (report.isEmpty()) {
      report = List.of(new HealthCheck(
          CheckStatus.WARN,
          "No modules found",
          "The engine module inventory is empty.",
          projectRoot.resolve("modules").toString()));
    }
    setStatus("Module inventory ready", ACCENT_NEUTRAL);
    setActivity(
        "Engine modules",
        modules.size() + " module" + (modules.size() == 1 ? "" : "s") + " discovered.",
        false,
        ACCENT_NEUTRAL);
    showReportDialog(
        "Engine Module Inventory",
        report,
        modules.size() + " configured engine module" + (modules.size() == 1 ? "" : "s"));
  }

  static List<String> discoverEngineModules(Path engineRoot) {
    if (engineRoot == null) return List.of();
    Path modulesRoot = engineRoot.resolve("modules");
    if (!Files.isDirectory(modulesRoot)) return List.of();
    try (var entries = Files.list(modulesRoot)) {
      return entries
          .filter(Files::isDirectory)
          .filter(path -> Files.isRegularFile(path.resolve("build.gradle.kts"))
              || Files.isRegularFile(path.resolve("build.gradle")))
          .map(path -> path.getFileName().toString())
          .sorted(String.CASE_INSENSITIVE_ORDER)
          .toList();
    } catch (IOException e) {
      return List.of();
    }
  }

  private void showEngineConfiguration() {
    String buildDir = HubText.firstNonBlank(readGradleProperty("jvnBuildDir"), "build/ (workspace default)");
    List<HealthCheck> report = List.of(
        new HealthCheck(
            CheckStatus.INFO,
            "Engine version",
            HubVersion.displayVersionLabel(readDiskVersion()),
            "Configured by jvnVersion."),
        new HealthCheck(
            CheckStatus.INFO,
            "Java toolchain",
            "Java " + HubText.firstNonBlank(readGradleProperty("javaVersion"), "not configured"),
            "Running Hub JVM: " + HubText.firstNonBlank(System.getProperty("java.version"), "unknown")),
        new HealthCheck(
            CheckStatus.INFO,
            "JavaFX",
            HubText.firstNonBlank(readGradleProperty("jvnJavaFxVersion"), "not configured"),
            "Shared JavaFX dependency version."),
        new HealthCheck(
            CheckStatus.INFO,
            "Build execution",
            "Parallel: " + enabledLabel(readGradleProperty("org.gradle.parallel"))
                + " · Cache: " + enabledLabel(readGradleProperty("org.gradle.caching")),
            describeGradleOptions()),
        new HealthCheck(
            CheckStatus.INFO,
            "Build output",
            buildDir,
            "Workspace build-output location."),
        new HealthCheck(
            CheckStatus.INFO,
            "Gradle wrapper",
            gradleCommand(),
            "Wrapper used for Hub build actions."));
    setStatus("Engine configuration ready", ACCENT_NEUTRAL);
    setActivity("Engine configuration", "Build and runtime properties loaded.", false, ACCENT_NEUTRAL);
    showReportDialog(
        "Engine Configuration",
        report,
        HubVersion.displayVersionLabel(readDiskVersion()) + " build environment");
  }

  private static String enabledLabel(String value) {
    return Boolean.parseBoolean(HubText.firstNonBlank(value, "false")) ? "enabled" : "disabled";
  }

  private void openEngineConfiguration() {
    Path configuration = projectRoot.resolve("gradle.properties");
    if (!Files.isRegularFile(configuration)) {
      setStatus("gradle.properties not found", ACCENT_ERROR);
      setActivity("Open configuration failed", configuration.toString(), false, ACCENT_ERROR);
      return;
    }
    try {
      java.awt.Desktop desktop = java.awt.Desktop.getDesktop();
      if (desktop.isSupported(java.awt.Desktop.Action.EDIT)) {
        desktop.edit(configuration.toFile());
      } else {
        desktop.open(configuration.toFile());
      }
      setStatus("Opened engine configuration", ACCENT_NEUTRAL);
    } catch (Exception e) {
      setStatus("Could not open engine configuration", ACCENT_ERROR);
      setActivity(
          "Open configuration failed",
          e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(),
          false,
          ACCENT_ERROR);
    }
  }

  private void copyEngineEnvironmentSummary() {
    String summary = String.join("\n",
        "JVN " + HubVersion.displayVersionLabel(readDiskVersion()),
        "Mode: " + (HubVersion.isRunningFromSource() ? "source" : "packaged"),
        "Revision: " + checkout.readGitValue(List.of("git", "rev-parse", "--short", "HEAD"), "unknown"),
        "Branch: " + EngineCheckout.resolveBranch(projectRoot),
        "Modules: " + discoverEngineModules(projectRoot).size(),
        "Java: " + HubText.firstNonBlank(System.getProperty("java.version"), "unknown")
            + " (toolchain " + HubText.firstNonBlank(readGradleProperty("javaVersion"), "unknown") + ")",
        "JavaFX: " + HubText.firstNonBlank(readGradleProperty("jvnJavaFxVersion"), "unknown"),
        "OS: " + HubText.firstNonBlank(System.getProperty("os.name"), "unknown")
            + " " + HubText.firstNonBlank(System.getProperty("os.arch"), "unknown"),
        "Engine root: " + projectRoot.toAbsolutePath());
    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary), null);
    setStatus("Copied engine environment summary", ACCENT_NEUTRAL);
    setActivity("Environment summary copied", "Ready to paste into an issue or support request.", false, ACCENT_NEUTRAL);
  }

  private List<HealthCheck> runHealthChecks() {
    List<HealthCheck> checks = new ArrayList<>();

    int requiredJava = readRequiredJavaVersion();
    int runtimeJava = parseJavaMajor(System.getProperty("java.version", ""));
    boolean javaOk = requiredJava <= 0 || runtimeJava <= 0 || runtimeJava >= requiredJava;
    checks.add(new HealthCheck(
        javaOk ? CheckStatus.PASS : CheckStatus.FAIL,
        "Java runtime",
        "Running Java " + HubText.firstNonBlank(System.getProperty("java.version"), "unknown")
            + (requiredJava > 0 ? "; project requests Java " + requiredJava + "." : "."),
        "java.home=" + HubText.firstNonBlank(System.getProperty("java.home"), "unknown")));

    Path wrapper = Path.of(gradleCommand());
    boolean wrapperExists = Files.isRegularFile(wrapper);
    boolean wrapperRunnable = wrapperExists && (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")
        || Files.isExecutable(wrapper));
    checks.add(new HealthCheck(
        wrapperRunnable ? CheckStatus.PASS : CheckStatus.FAIL,
        "Gradle wrapper",
        wrapperRunnable ? "Wrapper is present and runnable." : "Gradle wrapper is missing or not executable.",
        wrapper.toString()));

    Path gitDir = projectRoot.resolve(".git");
    CommandResult status = HubCommands.commandExists("git") && Files.isDirectory(gitDir)
        ? checkout.runGit(List.of("git", "-c", "core.quotePath=false", "status", "--porcelain=v1", "--untracked-files=all"), 8)
        : new CommandResult(-1, HubCommands.commandExists("git") ? ".git directory not found" : "git command not found");
    if (status.exitCode() == 0) {
      List<GitStatusEntry> entries = GitStatusEntry.parse(status.output());
      checks.add(new HealthCheck(
          entries.isEmpty() ? CheckStatus.PASS : CheckStatus.WARN,
          "Repository status",
          entries.isEmpty()
              ? "Working tree is clean."
              : entries.size() + " local change" + (entries.size() == 1 ? "" : "s") + " detected.",
          entries.isEmpty() ? "git status --porcelain returned no changes." : UpdatePreflight.summarizeEntries(entries)));
    } else {
      checks.add(new HealthCheck(
          CheckStatus.WARN,
          "Repository status",
          "Git status is unavailable.",
          status.output().strip()));
    }

    String javafxVersion = readGradleProperty("jvnJavaFxVersion");
    boolean hasJavaFxConfig = javafxVersion != null && !javafxVersion.isBlank()
        && Files.isRegularFile(projectRoot.resolve("modules/editor/build.gradle.kts"));
    checks.add(new HealthCheck(
        hasJavaFxConfig ? CheckStatus.PASS : CheckStatus.WARN,
        "JavaFX configuration",
        hasJavaFxConfig
            ? "Editor JavaFX runtime is configured for version " + javafxVersion + "."
            : "JavaFX configuration could not be confirmed.",
        "Validated gradle.properties and modules/editor/build.gradle.kts."));

    Path stateDir = projectRoot.resolve(".jvn");
    checks.add(checkWritableStateDirectory(stateDir));

    int incoming = checkout.readIncomingCommitCount();
    checks.add(new HealthCheck(
        incoming < 0 ? CheckStatus.WARN : CheckStatus.PASS,
        "Update status",
        incoming > 0
            ? incoming + " incoming commit" + (incoming == 1 ? "" : "s") + " available."
            : incoming == 0
                ? "Engine appears up to date with " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + "."
                : "Incoming update count is unavailable.",
        incoming < 0
            ? "Git unavailable, " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + " unavailable, or rev-list failed."
            : "Compared HEAD.." + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + "."));

    return checks;
  }

  private HealthCheck checkWritableStateDirectory(Path stateDir) {
    try {
      Files.createDirectories(stateDir);
      Path probe = Files.createTempFile(stateDir, "health-", ".tmp");
      Files.writeString(probe, "ok", StandardCharsets.UTF_8);
      Files.deleteIfExists(probe);
      return new HealthCheck(
          CheckStatus.PASS,
          "Writable .jvn state",
          "Hub state directory is writable.",
          stateDir.toAbsolutePath().toString());
    } catch (IOException e) {
      return new HealthCheck(
          CheckStatus.FAIL,
          "Writable .jvn state",
          "Hub state directory is not writable.",
          stateDir.toAbsolutePath() + "\n" + e.getMessage());
    }
  }

  private String healthSummary(List<HealthCheck> checks) {
    long failures = checks.stream().filter(c -> c.status() == CheckStatus.FAIL).count();
    long warnings = checks.stream().filter(c -> c.status() == CheckStatus.WARN).count();
    return failures > 0
        ? failures + " issue" + (failures == 1 ? "" : "s") + " need attention"
        : warnings > 0
            ? warnings + " warning" + (warnings == 1 ? "" : "s") + " to review"
            : "All lightweight checks passed";
  }

  private void showReportDialog(String title, List<HealthCheck> checks, String summary) {
    JDialog dialog = new JDialog(frame, title, true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

    JPanel root = new JPanel(new BorderLayout(0, ui(12)));
    root.setBackground(BG);
    root.setBorder(uiPadding(16, 16, 16, 16));

    root.add(dialogHeader(title, summary), BorderLayout.NORTH);

    JPanel rows = new JPanel();
    rows.setBackground(BG);
    rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
    for (int i = 0; i < checks.size(); i++) {
      rows.add(healthCheckCard(checks.get(i)));
      if (i < checks.size() - 1) rows.add(Box.createVerticalStrut(ui(8)));
    }

    JScrollPane scroll = new JScrollPane(rows);
    scroll.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
    scroll.setBackground(BG);
    scroll.getViewport().setBackground(BG);
    scroll.setPreferredSize(uiDimension(620, 390));
    styleScrollBar(scroll.getVerticalScrollBar());
    styleScrollBar(scroll.getHorizontalScrollBar());
    root.add(scroll, BorderLayout.CENTER);
    root.add(dialogFooter(dialog), BorderLayout.SOUTH);

    dialog.setContentPane(root);
    dialog.pack();
    dialog.setLocationRelativeTo(frame);
    dialog.setVisible(true);
  }

  private JPanel healthCheckCard(HealthCheck check) {
    JPanel card = new JPanel(new BorderLayout(ui(10), 0));
    card.setBackground(PANEL_BG);
    card.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(check.status().color()),
        uiPadding(10, 12, 10, 12)));

    JLabel icon = new JLabel(uiIcon(check.status().icon(), 18));
    card.add(icon, BorderLayout.WEST);

    JPanel text = new JPanel();
    text.setOpaque(false);
    text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
    JLabel title = new JLabel(check.title());
    title.setForeground(TEXT_PRIMARY);
    title.setFont(title.getFont().deriveFont(Font.BOLD, uiFont(13f)));
    JTextArea summary = dialogText(check.summary(), TEXT_SOFT, 11f, Font.PLAIN);
    JTextArea details = dialogText(check.details(), TEXT_MUTED, 10f, Font.PLAIN);
    details.setBorder(uiPadding(4, 0, 0, 0));
    title.setAlignmentX(Component.LEFT_ALIGNMENT);
    summary.setAlignmentX(Component.LEFT_ALIGNMENT);
    details.setAlignmentX(Component.LEFT_ALIGNMENT);
    text.add(title);
    text.add(Box.createVerticalStrut(ui(2)));
    text.add(summary);
    if (check.details() != null && !check.details().isBlank()) {
      text.add(details);
    }
    card.add(text, BorderLayout.CENTER);
    return card;
  }

  private void showAboutReport() {
    String version = HubVersion.displayVersionLabel(readDiskVersion());
    String sourceMode = HubVersion.isRunningFromSource() ? "Running from source" : "Packaged build";
    String commit = checkout.readGitValue(List.of("git", "rev-parse", "--short", "HEAD"), "unknown");
    String branch = checkout.readGitValue(List.of("git", "rev-parse", "--abbrev-ref", "HEAD"), "unknown");
    int incoming = checkout.readIncomingCommitCount();
    String updateStatus = incoming > 0
        ? incoming + " incoming commit" + (incoming == 1 ? "" : "s") + " available"
        : incoming == 0
            ? "Up to date"
            : "Unavailable";

    List<HealthCheck> report = List.of(
        new HealthCheck(CheckStatus.INFO, "Version", version, sourceMode),
        new HealthCheck(CheckStatus.INFO, "Source / build mode", sourceMode,
            HubVersion.isRunningFromSource()
                ? "Launched from compiled classes in the engine checkout."
                : "Launched from a packaged runtime artifact."),
        new HealthCheck(CheckStatus.INFO, "Git revision",
            commit + ("unknown".equals(branch) ? "" : " on " + branch),
            "Current engine checkout revision."),
        new HealthCheck(CheckStatus.INFO, "Install path",
            projectRoot.toAbsolutePath().toString(),
            "The hub uses this folder as its engine workspace."),
        new HealthCheck(CheckStatus.INFO,
            "Developer Mode",
            developerModeEnabled ? "Enabled" : "Disabled",
            developerModeEnabled
                ? "Run Tests is visible and launch commands receive developer-mode flags."
                : "Developer-focused actions are hidden from the main action grid."),
        new HealthCheck(CheckStatus.INFO,
            "Gradle options",
            describeGradleOptions(),
            developerModeEnabled
                ? "These options are applied before the Gradle task name."
                : "Enable Developer Mode to apply configurable Gradle options."),
        new HealthCheck(safeModeEnabled ? CheckStatus.WARN : CheckStatus.INFO,
            "Safe Mode",
            safeModeEnabled ? "Enabled" : "Disabled",
            safeModeEnabled
                ? "Editor-side launches receive safe-mode flags while preserving the normal Gradle cache."
                : "Editor-side launches use the standard startup path."),
        new HealthCheck(incoming > 0 ? CheckStatus.WARN : incoming == 0 ? CheckStatus.PASS : CheckStatus.INFO,
            "Update status", updateStatus, "Compared HEAD.." + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + "."),
        new HealthCheck(CheckStatus.INFO, "Java runtime",
            HubText.firstNonBlank(System.getProperty("java.version"), "unknown"),
            "java.home=" + HubText.firstNonBlank(System.getProperty("java.home"), "unknown")),
        new HealthCheck(CheckStatus.INFO, "Operating system",
            HubText.firstNonBlank(System.getProperty("os.name"), "unknown"),
            HubText.firstNonBlank(System.getProperty("os.arch"), "unknown")),
        new HealthCheck(CheckStatus.INFO, "Display scale",
            displayScaleSummary(),
            displayScaleDetails())
    );
    setStatus("Engine info ready", ACCENT_NEUTRAL);
    setActivity("Engine info", version + " · " + sourceMode, false, ACCENT_NEUTRAL);
    showReportDialog("About / Version Info", report, version + " · " + sourceMode);
  }

  private JPanel dialogHeader(String titleText, String subtitleText) {
    JLabel title = new JLabel(titleText);
    title.setForeground(TEXT_PRIMARY);
    title.setFont(title.getFont().deriveFont(Font.BOLD, uiFont(16f)));
    JLabel subtitle = new JLabel(subtitleText == null ? "" : subtitleText);
    subtitle.setForeground(TEXT_MUTED);
    subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, uiFont(11f)));

    JPanel box = new JPanel();
    box.setOpaque(false);
    box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
    title.setAlignmentX(Component.LEFT_ALIGNMENT);
    subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
    box.add(title);
    box.add(Box.createVerticalStrut(ui(2)));
    box.add(subtitle);
    return box;
  }

  private JPanel dialogFooter(JDialog dialog) {
    FlatButton close = new FlatButton("Close",
        uiIcon(CommandIcon.Kind.CLOSE, 14), null);
    close.addActionListener(e -> dialog.dispose());
    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    footer.setOpaque(false);
    footer.add(close);
    return footer;
  }

  private JButton makeAction(String label, String tooltip, CommandIcon.Kind iconKind,
                             Color accentOrNull, Runnable action) {
    FlatButton button = new FlatButton(label, uiIcon(iconKind, 26), accentOrNull);
    button.setToolTipText(tooltip);
    button.addActionListener(e -> action.run());
    actionButtons.add(button);
    return button;
  }

  // --- Task execution --------------------------------------------------------

  /**
   * Runs {@code action} immediately, or first warns the user that the engine is behind
   * origin/stable when the last update check reported one or more incoming commits.
   * Choosing "Update Now" triggers {@link #updateEngine()}; "Run Anyway" proceeds with
   * the original action; closing the dialog cancels entirely.
   */
  private void guardedRun(String label, Runnable action) {
    if (lastKnownIncoming <= 0) {
      action.run();
      return;
    }
    String commitWord = lastKnownIncoming == 1 ? "commit" : "commits";
    int choice = showUpdateDialog(
        "Engine Update Available",
        "Your engine is " + lastKnownIncoming + " " + commitWord + " behind " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ".",
        "Running '" + label + "' without updating may cause unexpected behaviour "
            + "or use outdated project files.\n\n"
            + "Click 'Update Now' to pull the latest changes first, "
            + "or 'Run Anyway' to continue with the current version.",
        new String[]{"Update Now", "Run Anyway"},
        UpdateDialogTone.WARNING);
    if (choice == 0) {
      updateEngine();
    } else {
      action.run();
    }
  }

  private void runGradle(String task, String label) {
    if (!acquire(label, true)) return;
    List<String> cmd = new ArrayList<>();
    cmd.add(gradleCommand());
    cmd.add("--console=plain");
    if (RenderPipelineSettings.isManagedGradleTask(task)) {
      cmd.add("-D" + RenderPipelineSettings.GRAPHICS_MODE_PROPERTY + "=" + renderPipelineMode.id());
    }
    if (developerModeEnabled) {
      cmd.add("-Djvn.hub.developerMode=true");
      cmd.add("-Djvn.editor.developerMode=true");
      cmd.add("-Djvn.launcher.developerMode=true");
      cmd.add("-Djvn.help.developerMode=true");
      cmd.addAll(developerGradleOptions());
    }
    if (safeModeEnabled) {
      cmd.add("-Djvn.hub.safeMode=true");
      cmd.add("-Djvn.editor.safeMode=true");
      cmd.add("-Djvn.launcher.safeMode=true");
      cmd.add("-Djvn.help.safeMode=true");
    }
    if (shouldPreferConfigurationCache(task)) {
      cmd.add("--configuration-cache");
    }
    if (shouldLimitLaunchWorkers(task)) {
      cmd.add("--max-workers=" + balancedLaunchWorkerCount());
    }
    cmd.add(task);
    processHistory.append("Gradle command assembled.");
    startProcess(cmd, label, managedApplicationEnvironment(task));
  }

  private List<String> installedAppCommand(String app, String label) {
    List<String> command = new ArrayList<>();
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    command.add(Path.of(System.getProperty("java.home"), "bin",
        os.startsWith("windows") ? "java.exe" : "java").toString());
    try {
      if (Files.isRegularFile(jvmLaunchArgumentsFile)) {
        Files.readAllLines(jvmLaunchArgumentsFile).stream()
            .map(String::trim).filter(value -> !value.isEmpty()).forEach(command::add);
      }
    } catch (IOException error) {
      javax.swing.JOptionPane.showMessageDialog(null, "Cannot read JVM preferences. Reset them or check access to "
          + jvmLaunchArgumentsFile, label, javax.swing.JOptionPane.ERROR_MESSAGE);
      return List.of();
    }
    for (String component : List.of("hub", "editor", "launcher", "help")) {
      if (developerModeEnabled) command.add("-Djvn." + component + ".developerMode=true");
      if (safeModeEnabled) command.add("-Djvn." + component + ".safeMode=true");
    }
    command.add("-Djvn.graphics.mode=" + renderPipelineMode.id());
    if (renderPipelineMode == RenderPipelineSettings.Mode.SOFTWARE) command.add("-Dprism.order=sw");
    if (renderPipelineMode == RenderPipelineSettings.Mode.HARDWARE) {
      command.add(os.startsWith("windows") ? "-Dprism.order=d3d,sw" : "-Dprism.order=es2,sw");
    }
    if (os.startsWith("mac")) command.add("-Xdock:name=JVN Editor");
    command.add("-Djvn.desktop.root=" + projectRoot.toAbsolutePath().normalize());
    command.add("@.jvn-desktop/" + (app.equals("runtime") ? "runtime" : "editor") + ".args");
    command.add(switch (app) {
      case "probe" -> "com.jvn.editor.GraphicsProbe";
      case "benchmark" -> "com.jvn.editor.RenderBenchmark";
      case "launcher" -> "com.jvn.editor.JvnLauncherApp";
      case "runtime" -> "com.jvn.runtime.JvnApp";
      default -> "com.jvn.editor.EditorLauncher";
    });
    return command;
  }

  private void runFastApp(String app, String label) {
    boolean installed = !HubVersion.isRunningFromSource() && Files.isRegularFile(projectRoot.resolve(".jvn-desktop/editor.args"));
    List<String> prepared = installed ? installedAppCommand(app, label) : List.of();
    if (installed && prepared.isEmpty()) return;
    if (!installed && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
      runGradle(app.equals("runtime") ? ":runtime:run" : ":editor:run", label);
      return;
    }
    if (!acquire(label, true)) return;
    List<String> cmd = new ArrayList<>();
    if (installed) {
      appendLog("[hub] Starting " + app + " offline with the bundled Java runtime.");
      startProcess(prepared, label, managedApplicationEnvironment(app));
      return;
    }
    cmd.add(projectRoot.resolve("scripts").resolve("launch-app.sh").toString());
    cmd.add(app);
    if (developerModeEnabled) cmd.add("--developer-mode");
    if (safeModeEnabled) cmd.add("--safe-mode");
    processHistory.append("Cache-first launch command assembled.");
    startProcess(cmd, label, managedApplicationEnvironment(app));
  }

  private void runProfiledEditor() {
    if (!acquire("Profile Editor", true)) return;
    List<String> cmd = new ArrayList<>();
    if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
      cmd.add(gradleCommand());
      cmd.add("--console=plain");
      cmd.add("-D" + RenderPipelineSettings.GRAPHICS_MODE_PROPERTY + "=" + renderPipelineMode.id());
      cmd.add("--max-workers=" + balancedLaunchWorkerCount());
      cmd.add(":editor:run");
    } else {
      cmd.add(projectRoot.resolve("scripts").resolve("launch-app.sh").toString());
      cmd.add("editor");
      cmd.add("--jfr");
      if (developerModeEnabled) cmd.add("--developer-mode");
      if (safeModeEnabled) cmd.add("--safe-mode");
    }
    processHistory.append("Profiled launch command assembled.");
    startProcess(cmd, "Profile Editor", Map.of(
        "JVN_PROFILE_JFR", "1",
        "JVN_PROFILE_DIR", RenderPipelineSettings.profileDirectory(System.getProperty("os.name", ""),
            Path.of(System.getProperty("user.home", ".")), System.getenv()).toString(),
        "JVN_APP_JAVA_OPTS_FILE", jvmLaunchArgumentsFile.toAbsolutePath().toString()));
  }

  private boolean shouldPreferConfigurationCache(String task) {
    if (safeModeEnabled) return false;
    if (hasConfigurationCacheFlag()) return false;
    return switch (task) {
      case ":editor:run", ":runtime:run",
          "build", "test", "check", "ci", "compileAll", "quickCheck" -> true;
      default -> false;
    };
  }

  private boolean hasConfigurationCacheFlag() {
    for (String arg : HubCommands.splitExtraGradleArgs(gradleExtraArgs)) {
      if (arg.equals("--configuration-cache")
          || arg.startsWith("--configuration-cache=")
          || arg.equals("--no-configuration-cache")
          || arg.equals("-Dorg.gradle.configuration-cache")
          || arg.startsWith("-Dorg.gradle.configuration-cache=")) {
        return true;
      }
    }
    return false;
  }

  private boolean shouldLimitLaunchWorkers(String task) {
    if (hasMaxWorkersFlag()) return false;
    return switch (task) {
      case ":editor:run", ":runtime:run" -> true;
      default -> false;
    };
  }

  private boolean hasMaxWorkersFlag() {
    for (String arg : HubCommands.splitExtraGradleArgs(gradleExtraArgs)) {
      if (arg.equals("--max-workers") || arg.startsWith("--max-workers=")) {
        return true;
      }
    }
    return false;
  }

  private int balancedLaunchWorkerCount() {
    int processors = Math.max(1, Runtime.getRuntime().availableProcessors());
    return Math.max(2, processors <= 4 ? 2 : processors - 2);
  }

  private List<String> developerGradleOptions() {
    List<String> options = new ArrayList<>();
    if (gradleStacktraceEnabled) options.add("--stacktrace");
    if (gradleDebugLoggingEnabled) {
      options.add("--debug");
    } else if (gradleInfoLoggingEnabled) {
      options.add("--info");
    }
    if (gradleOfflineEnabled) {
      options.add("--offline");
    } else if (gradleRefreshDependenciesEnabled) {
      options.add("--refresh-dependencies");
    }
    if (gradleNoBuildCacheEnabled) options.add("--no-build-cache");
    if (gradleNoDaemonEnabled) options.add("--no-daemon");
    options.addAll(HubCommands.splitExtraGradleArgs(gradleExtraArgs));
    return options;
  }

  private String describeGradleOptions() {
    if (!developerModeEnabled) return "Developer Mode is off.";
    List<String> options = developerGradleOptions();
    return options.isEmpty() ? "No additional Gradle flags." : String.join(" ", options);
  }

  private void openDocumentationWebsite() {
    openWebsite("Documentation website", PUBLIC_DOCUMENTATION_URL);
  }

  private void openSourceRepository() {
    openWebsite("Source repository", SOURCE_REPOSITORY_URL);
  }

  private void openWebsite(String label, String url) {
    try {
      if (!java.awt.Desktop.isDesktopSupported()
          || !java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
        throw new IOException("Desktop browser integration is not available.");
      }
      java.awt.Desktop.getDesktop().browse(URI.create(url));
      setActivity(label, url, false, ACCENT_NEUTRAL);
    } catch (Exception ex) {
      String detail = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
      appendLog("[hub] could not open " + label.toLowerCase(Locale.ROOT) + ": " + detail);
      setActivity("Open website failed", detail, false, ACCENT_ERROR);
    }
  }

  private void updateEngine() {
    if (!HubVersion.isRunningFromSource() && !Files.isDirectory(projectRoot.resolve(".git"))) {
      openWebsite("Install or restore an Engine Hub version", SOURCE_REPOSITORY_URL + "/releases");
      return;
    }
    if (runningProcess.get() != null) {
      appendLog("[hub] a task is already running; wait for it to finish or cancel it.");
      return;
    }
    UpdateProgressDialog progress = showUpdateProgress();
    progress.begin(
        "Preparing engine update",
        "Inspecting the checkout before integrating " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ".",
        "Preflight status: running\nRemote target: " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF);
    if (updateEngineButton != null) updateEngineButton.setChecking(true);
    setButtonsEnabled(false);
    startSteps("Update Engine");
    setActivity("Inspecting update readiness", "Checking Git worktree before pulling.", true, ACCENT_NEUTRAL);
    new SwingWorker<UpdatePreflightInspection, Void>() {
      @Override protected UpdatePreflightInspection doInBackground() {
        String beforeRevision = checkout.readGitValue(
            List.of("git", "rev-parse", "--short", "HEAD"), "unknown");
        String branch = checkout.readGitValue(
            List.of("git", "rev-parse", "--abbrev-ref", "HEAD"), "unknown");
        String version = readDiskVersion();
        return new UpdatePreflightInspection(
            checkout.inspectUpdatePreflight(),
            new EngineUpdateReport.UpdateAttempt(beforeRevision, branch, version, System.nanoTime()));
      }

      @Override protected void done() {
        setButtonsEnabled(true);
        UpdatePreflightInspection inspection;
        try {
          inspection = get();
        } catch (Exception ex) {
          inspection = new UpdatePreflightInspection(
              UpdatePreflight.unavailable(HubText.exceptionMessage(ex)),
              new EngineUpdateReport.UpdateAttempt("unknown", "unknown", readDiskVersion(), System.nanoTime()));
        }
        activeUpdateAttempt.set(inspection.attempt());
        handleUpdatePreflight(inspection.preflight());
      }
    }.execute();
  }

  private void handleUpdatePreflight(UpdatePreflight preflight) {
    completeCurrentStep("Git worktree inspected.");
    updateProgress(
        "Engine update ready",
        "The checkout was inspected. Preparing the integration command.",
        "Preflight status: " + (preflight.statusUnavailable() ? "unavailable" : "complete")
            + "\nLocal changes: " + preflight.allChanges().size()
            + "\nInterrupted Git operations: " + preflight.interruptedGitOperations().size(),
        true,
        UpdateDialogTone.QUESTION);
    if (preflight.statusUnavailable()) {
      if (!confirmUpdateWithUnknownStatus(preflight.statusError())) {
        cancelUpdateLifecycle("Preflight status was unavailable and the update was cancelled.");
        return;
      }
    } else if (preflight.hasInterruptedGitOperation() || preflight.hasChanges()) {
      if (safeModeEnabled && preflight.hasInterruptedGitOperation()) {
        finishSteps(false, "Safe Mode recovery started.");
        recoverSafeModeUpdateFailure("Interrupted Git operation found before update.\n\n" + preflight.summary());
        return;
      }
      if (safeModeEnabled && preflight.hasChanges() && !preflight.onlyBuildOutput()) {
        completeCurrentStep("Local changes detected; Safe Mode will use Git autostash.");
        appendLog("[hub] Safe Mode: local changes detected; using git pull --rebase --autostash "
            + EngineCheckout.ENGINE_UPDATE_REMOTE + " " + EngineCheckout.ENGINE_UPDATE_BRANCH + ".");
        startUpdateEngine();
        return;
      }
      UpdatePreflightAction action = chooseUpdatePreflightAction(preflight);
      if (action == UpdatePreflightAction.CANCEL) {
        cancelUpdateLifecycle("Local checkout changes were left untouched.");
        return;
      }
      cleanBeforeUpdate(preflight);
      return;
    }
    startUpdateEngine();
  }

  private void startUpdateEngine() {
    if (!acquire("Update Engine", false)) return;
    if (updateEngineButton != null) updateEngineButton.setChecking(true);
    List<String> cmd = safeModeEnabled
        ? List.of("git", "pull", "--rebase", "--autostash", EngineCheckout.ENGINE_UPDATE_REMOTE, EngineCheckout.ENGINE_UPDATE_BRANCH)
        : List.of("git", "pull", "--rebase", EngineCheckout.ENGINE_UPDATE_REMOTE, EngineCheckout.ENGINE_UPDATE_BRANCH);
    completeCurrentStep("Git command assembled.");
    advanceStep("Fetching from " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ".");
    if (safeModeEnabled) {
      appendLog("[hub] Safe Mode: Update Engine will autostash tracked local changes and auto-recover failed rebase state.");
    }
    updateProgress(
        "Updating JVN Engine Hub",
        "Fetching and integrating " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ".",
        "Integration command: " + HubCommands.quoteCommandForLog(cmd)
            + "\nSafe Mode autostash: " + (safeModeEnabled ? "enabled" : "disabled")
            + "\nIntegration status: running",
        true,
        UpdateDialogTone.QUESTION);
    appendLog("$ " + String.join(" ", cmd));
    startProcess(cmd, "Update Engine");
  }

  private void cancelUpdateLifecycle(String technicalReason) {
    setButtonsEnabled(true);
    if (updateEngineButton != null) updateEngineButton.setChecking(false);
    finishSteps(false, "Update cancelled before pull.");
    setActivity("Update cancelled", "No engine files were changed.", false, TEXT_MUTED);
    updateProgress(
        "Engine update cancelled",
        "No update was integrated and the Hub will remain open.",
        "Integration status: cancelled\n" + technicalReason,
        false,
        UpdateDialogTone.WARNING);
  }

  private boolean confirmUpdateWithUnknownStatus(String details) {
    String[] options = {"Update Anyway", "Cancel"};
    int choice = showUpdateDialog(
        "Update Engine",
        "The hub could not check whether local engine files have changed.",
        "Updating may still work, but Git may stop if local files would be overwritten.\n\n" + details,
        options,
        UpdateDialogTone.WARNING);
    return choice == 0;
  }

  private UpdatePreflightAction chooseUpdatePreflightAction(UpdatePreflight preflight) {
    if (preflight.hasInterruptedGitOperation()) {
      String[] options = {"Abort Git Operation and Update", "Cancel"};
      int choice = showUpdateDialog(
          "Interrupted Git Update Found",
          "Update Engine found an unfinished Git operation in the engine checkout.",
          "This usually happens after a previous update failed during rebase or conflict resolution. "
              + "The Hub can abort that unfinished Git operation, clean the checkout, and retry the update.\n\n"
              + preflight.summary(),
          options,
          UpdateDialogTone.WARNING);
      return choice == 0 ? UpdatePreflightAction.CLEAN_AND_UPDATE : UpdatePreflightAction.CANCEL;
    }

    if (preflight.onlyBuildOutput()) {
      String[] options = {"Clear Build Output and Update", "Cancel"};
      int choice = showUpdateDialog(
          "Clear Build Output?",
          "Update Engine found generated build output in the engine checkout.",
          "Build output can be safely recreated. Clear these files before updating?\n\n"
              + preflight.summary(),
          options,
          UpdateDialogTone.QUESTION);
      return choice == 0 ? UpdatePreflightAction.CLEAN_AND_UPDATE : UpdatePreflightAction.CANCEL;
    }

    String[] options = {"Clean Changes and Update", "Cancel"};
    int choice = showUpdateDialog(
        "Local Engine Changes Found",
        "Update Engine found local changes that do not look like build output.",
        "Cleaning will permanently discard these local engine changes and delete untracked files.\n"
            + "Choose Cancel if you want to keep or commit them first.\n\n"
            + preflight.summary(),
        options,
        UpdateDialogTone.DANGER);
    return choice == 0 ? UpdatePreflightAction.CLEAN_AND_UPDATE : UpdatePreflightAction.CANCEL;
  }

  private int showUpdateDialog(
      String title,
      String message,
      String details,
      String[] options,
      UpdateDialogTone tone
  ) {
    boolean hasSecondaryOption = options != null
        && options.length > 1
        && options[1] != null
        && !options[1].isBlank();
    AtomicReference<Integer> result = new AtomicReference<>(hasSecondaryOption ? 1 : 0);

    JDialog dialog = new JDialog(frame, title, true);
    dialog.setUndecorated(true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.getRootPane().setBorder(BorderFactory.createLineBorder(tone.borderColor(), 1));

    JPanel card = new JPanel(new BorderLayout(0, ui(16)));
    card.setBackground(PANEL_BG);
    card.setBorder(uiPadding(18, 20, 18, 20));

    JPanel header = new JPanel(new BorderLayout(ui(14), 0));
    header.setOpaque(false);
    header.add(new JLabel(uiIcon(tone.icon, 34)), BorderLayout.WEST);

    JPanel titleStack = new JPanel();
    titleStack.setOpaque(false);
    titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));

    JLabel titleLabel = new JLabel(title == null || title.isBlank() ? "Update Engine" : title.trim());
    titleLabel.setForeground(TEXT_PRIMARY);
    titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, uiFont(17f)));
    titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

    JTextArea messageArea = dialogText(message, TEXT_SOFT, 12f, Font.BOLD);
    messageArea.setAlignmentX(Component.LEFT_ALIGNMENT);
    messageArea.setBorder(uiPadding(4, 0, 0, 0));

    titleStack.add(titleLabel);
    titleStack.add(messageArea);
    header.add(titleStack, BorderLayout.CENTER);

    JButton close = iconOnlyButton(uiIcon(CommandIcon.Kind.CLOSE, 12));
    close.addActionListener(e -> {
      result.set(hasSecondaryOption ? 1 : 0);
      dialog.dispose();
    });
    header.add(close, BorderLayout.EAST);
    card.add(header, BorderLayout.NORTH);

    JTextArea detailArea = dialogText(details, LOG_TEXT, 11f, Font.PLAIN);
    detailArea.setBorder(uiPadding(10, 12, 10, 12));
    detailArea.setCaretPosition(0);

    JScrollPane scroll = new JScrollPane(detailArea);
    scroll.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
    scroll.setBackground(BG);
    scroll.getViewport().setBackground(BG);
    scroll.setPreferredSize(uiDimension(540, 190));
    styleScrollBar(scroll.getVerticalScrollBar());
    styleScrollBar(scroll.getHorizontalScrollBar());
    card.add(scroll, BorderLayout.CENTER);

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ui(10), 0));
    actions.setOpaque(false);

    String cancelLabel = hasSecondaryOption ? options[1] : "";
    String primaryLabel = options != null && options.length > 0 && options[0] != null ? options[0] : "Update";

    if (hasSecondaryOption) {
      FlatButton cancel = new FlatButton(cancelLabel, null, null);
      cancel.addActionListener(e -> {
        result.set(1);
        dialog.dispose();
      });
      actions.add(cancel);
    }

    FlatButton primary = new FlatButton(primaryLabel, null, tone.primaryColor());
    primary.addActionListener(e -> {
      result.set(0);
      dialog.dispose();
    });

    actions.add(primary);
    card.add(actions, BorderLayout.SOUTH);

    dialog.setContentPane(card);
    dialog.pack();
    dialog.setMinimumSize(uiDimension(620, 330));
    dialog.setLocationRelativeTo(frame);
    dialog.getRootPane().setDefaultButton(primary);
    dialog.getRootPane().registerKeyboardAction(
        e -> {
          result.set(hasSecondaryOption ? 1 : 0);
          dialog.dispose();
        },
        javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
        JComponent.WHEN_IN_FOCUSED_WINDOW);
    dialog.setVisible(true);

    return result.get();
  }

  private static JTextArea dialogText(String text, Color color, float size, int style) {
    JTextArea area = new JTextArea(text == null ? "" : text);
    area.setEditable(false);
    area.setFocusable(false);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setOpaque(false);
    area.setForeground(color);
    area.setFont(area.getFont().deriveFont(style, uiFont(size)));
    return area;
  }

  private static JButton iconOnlyButton(Icon icon) {
    JButton button = new JButton(icon);
    button.setBorder(uiPadding(6, 6, 6, 6));
    button.setContentAreaFilled(false);
    button.setBorderPainted(false);
    button.setFocusPainted(false);
    button.setOpaque(false);
    button.setRolloverEnabled(true);
    button.setToolTipText("Close");
    return button;
  }

  private UpdateProgressDialog showUpdateProgress() {
    UpdateProgressDialog existing = updateProgressDialog.get();
    if (existing != null && existing.isDisplayable()) {
      existing.showCentered();
      return existing;
    }
    UpdateProgressDialog created = new UpdateProgressDialog();
    updateProgressDialog.set(created);
    created.showCentered();
    return created;
  }

  private void updateProgress(
      String title,
      String message,
      String details,
      boolean running,
      UpdateDialogTone tone
  ) {
    SwingUtilities.invokeLater(() -> {
      UpdateProgressDialog dialog = updateProgressDialog.get();
      if (dialog == null || !dialog.isDisplayable()) return;
      dialog.update(title, message, details, running, tone);
    });
  }

  private void appendUpdateProgressOutput(String line) {
    SwingUtilities.invokeLater(() -> {
      UpdateProgressDialog dialog = updateProgressDialog.get();
      if (dialog != null && dialog.isDisplayable()) dialog.appendTechnicalLine(line);
    });
  }

  private void cleanBeforeUpdate(UpdatePreflight preflight) {
    setButtonsEnabled(false);
    updateProgress(
        "Preparing the engine checkout",
        preflight.hasInterruptedGitOperation()
            ? "Recovering an interrupted Git operation before updating."
            : "Removing the approved local files before updating.",
        "Checkout cleanup: running\n"
            + (preflight.summary().isBlank() ? "No local file details." : preflight.summary()),
        true,
        UpdateDialogTone.WARNING);
    setStatus(preflight.hasInterruptedGitOperation() ? "Recovering Git checkout" : "Cleaning before update", ACCENT_NEUTRAL);
    startSteps("Clean Before Update");
    setActivity(
        preflight.hasInterruptedGitOperation()
            ? "Recovering Git checkout"
            : preflight.onlyBuildOutput() ? "Clearing build output" : "Cleaning local engine changes",
        "Preparing the engine checkout for update.",
        true,
        ACCENT_NEUTRAL);

    new SwingWorker<Boolean, String>() {
      private String failure = "";

      @Override protected Boolean doInBackground() {
        publish("[hub] cleaning local files before Update Engine...");
        CommandResult result = preflight.onlyBuildOutput() && !preflight.hasInterruptedGitOperation()
            ? checkout.cleanBuildOutputChanges(preflight)
            : checkout.cleanAllLocalChanges();
        if (result.exitCode() != 0) {
          failure = result.output().strip().isBlank()
              ? "clean command failed with exit " + result.exitCode()
              : HubText.compactMessage(result.output());
          return false;
        }
        return true;
      }

      @Override protected void process(List<String> chunks) {
        if (!chunks.isEmpty()) {
          updateStepsFromOutput("Clean Before Update", chunks.get(chunks.size() - 1));
          appendLog(chunks.get(chunks.size() - 1));
        }
      }

      @Override protected void done() {
        setButtonsEnabled(true);
        boolean ok = false;
        try {
          ok = get();
        } catch (Exception e) {
          failure = e.getMessage();
        }
        if (!ok) {
          if (updateEngineButton != null) updateEngineButton.setChecking(false);
          setStatus("Clean failed", ACCENT_ERROR);
          finishSteps(false, failure == null || failure.isBlank() ? "Clean failed." : failure);
          setActivity("Clean failed", failure == null || failure.isBlank() ? "Git could not clean the checkout." : failure,
              false, ACCENT_ERROR);
          updateProgress(
              "Engine update could not start",
              "The checkout cleanup failed, so no update was integrated.",
              "Integration status: not started\nCleanup status: failed\nTechnical result: "
                  + HubText.firstNonBlank(failure, "Git could not clean the checkout."),
              false,
              UpdateDialogTone.DANGER);
          return;
        }
        finishSteps(true, "Checkout cleaned.");
        setActivity("Clean complete", "Starting engine update.", true, ACCENT_NEUTRAL);
        startUpdateEngine();
      }
    }.execute();
  }

  private void installShortcuts() {
    if (runningProcess.get() != null) {
      appendLog("[hub] a task is already running; wait for it to finish or cancel it.");
      return;
    }
    startSteps("Build Shortcuts");
    setActivity("Preparing shortcuts", "Detecting operating system.", true, ACCENT_NEUTRAL);
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    List<String> cmd = new ArrayList<>();
    Path script;
    String label = "Build Shortcuts";

    if (os.contains("win")) {
      script = projectRoot.resolve("install-windows-launcher.ps1");
      cmd.add(windowsPowerShellCommand());
      cmd.add("-NoProfile");
      cmd.add("-ExecutionPolicy");
      cmd.add("Bypass");
      cmd.add("-File");
      cmd.add(script.toAbsolutePath().toString());
    } else if (os.contains("mac") || os.contains("darwin")) {
      script = projectRoot.resolve("install-macos-launcher.sh");
      cmd.add("bash");
      cmd.add(script.toAbsolutePath().toString());
    } else {
      script = projectRoot.resolve("install-linux-launcher.sh");
      cmd.add("bash");
      cmd.add(script.toAbsolutePath().toString());
    }
    completeCurrentStep("Operating system detected.");
    advanceStep("Looking for shortcut installer.");

    if (!Files.isRegularFile(script)) {
      appendLog("[hub] shortcut installer not found: " + script.toAbsolutePath());
      setStatus("Failed: " + label, ACCENT_ERROR);
      finishSteps(false, "Shortcut installer not found.");
      setActivity("Failed: " + label, "Shortcut installer not found.", false, ACCENT_ERROR);
      return;
    }

    if (!acquire(label, false)) return;
    completeCurrentStep("Installer command assembled.");
    advanceStep("Starting shortcut installer.");
    appendLog("$ " + HubCommands.quoteCommandForLog(cmd));
    startProcess(cmd, label);
  }

  private boolean acquire(String label, boolean useProcessHistory) {
    if (runningProcess.get() != null) {
      appendLog("[hub] a task is already running; wait for it to finish or cancel it.");
      return false;
    }
    setButtonsEnabled(false);
    setStatus("Running: " + label + activeModeSuffix(), activeModeColor());
    if (useProcessHistory) {
      showingProcessHistory = true;
      activeStepLabel = label;
      activeStepIndex = -1;
      activityPanel.setProgress(0);
      activityLayout.show(activityViews, "history");
      processHistory.reset("Preparing " + label);
    } else {
      startSteps(label);
    }
    setActivity("Working on " + label, activeModeActivityDetail(), true, activeModeColor());
    return true;
  }

  private String activeModeSuffix() {
    if (developerModeEnabled && safeModeEnabled) return " (Developer + Safe Mode)";
    if (developerModeEnabled) return " (Developer Mode)";
    if (safeModeEnabled) return " (Safe Mode)";
    return "";
  }

  private Color activeModeColor() {
    if (safeModeEnabled) return ACCENT_SAFE;
    if (developerModeEnabled) return ACCENT_DEV;
    return ACCENT_NEUTRAL;
  }

  private String activeModeActivityDetail() {
    if (developerModeEnabled && safeModeEnabled) {
      return "Developer diagnostics are enabled while launch state is isolated.";
    }
    if (developerModeEnabled) return "Developer Mode is exposing engineering-focused launch behavior.";
    if (safeModeEnabled) return "Safe Mode flags are enabled for this process.";
    return "This can take a moment.";
  }

  private void release(String label, int exitCode) {
    runningProcess.set(null);
    setButtonsEnabled(true);
    refreshModeMenus();
    Color tone = exitCode == 0 ? ACCENT_GREEN : ACCENT_ERROR;
    String prefix = exitCode == 0 ? "Done" : "Failed (exit " + exitCode + ")";
    setStatus(prefix + ": " + label, tone);
    if (showingProcessHistory) {
      processHistory.append(label + " exited with code " + exitCode);
      activeStepLabel = "";
      activityPanel.setProgress(exitCode == 0 ? 1 : 0);
    } else {
      finishSteps(exitCode == 0,
          exitCode == 0 ? "All stages completed." : "Stopped before every stage completed.");
    }
    setActivity(prefix + ": " + label,
        exitCode == 0 ? "Ready for the next action." : "Check the terminal or generated launcher log for details.",
        false,
        tone);
  }

  private void startProcess(List<String> command, String label) {
    startProcess(command, label, Map.of());
  }

  private void startProcess(
      List<String> command,
      String label,
      Map<String, String> launchEnvironment) {
    RenderPipelineSettings.Mode launchPipelineMode = renderPipelineMode;
    RenderPipelineSettings.Options launchPipelineOptions = renderPipelineOptions;
    boolean graphics = RenderPipelineSettings.isManagedLaunchCommand(command);
    if (graphics) renderSession.begin(label, launchPipelineMode, launchPipelineOptions);
    Map<String, String> extraEnvironment = launchEnvironment == null
        ? Map.of()
        : Map.copyOf(launchEnvironment);
    new SwingWorker<Integer, String>() {
      private String lastOutput = "";
      private final StringBuilder fullOutput = new StringBuilder();
      private final List<String> recentOutput = new ArrayList<>();

      @Override protected Integer doInBackground() throws Exception {
        ProcessBuilder pb = new ProcessBuilder(command)
            .directory(projectRoot.toFile())
            .redirectErrorStream(true);
        publish("[jvn-progress] Preparing the Java environment");
        pb.environment().put("JVN_HUB_PROGRESS", "1");
        HubCommands.configurePackagedJava(pb);
        pb.environment().putAll(extraEnvironment);
        boolean managedGraphicsLaunch = RenderPipelineSettings.applyLaunchEnvironment(
            pb.environment(), command, launchPipelineMode, launchPipelineOptions);
        if (managedGraphicsLaunch) {
          renderGraphCapture.beginSession(label, launchPipelineOptions.printRenderGraph());
          publish("[jvn-progress] Configured render pipeline: " + launchPipelineMode.displayName()
              + " (" + launchPipelineMode.backendOrder(System.getProperty("os.name", "")) + ").");
        }
        if (isGradleWrapperCommand(command)) {
          Path packagedGradleHome = projectRoot.resolve(".jvn-gradle-user-home");
          if (isPackagedGradleHome(packagedGradleHome)) {
            pb.environment().put("GRADLE_USER_HOME", packagedGradleHome.toAbsolutePath().toString());
            publish("[jvn-progress] Using the packaged Gradle cache");
          } else if (Files.isDirectory(packagedGradleHome)) {
            publish("[jvn-progress] Using the default Gradle cache");
          }
        }
        Process process;
        try {
          publish("[jvn-progress] Starting the child process");
          publish("[hub] preparing process environment...");
          process = pb.start();
        } catch (IOException e) {
          if (managedGraphicsLaunch) renderGraphCapture.endSession();
          publish("[hub] failed to start process: " + e.getMessage());
          return -1;
        }
        runningProcess.set(process);
        SwingUtilities.invokeLater(JvnHub.this::refreshModeMenus);
        publish("[jvn-progress] Connected to process " + process.pid() + ". Reading output.");
        publish("[hub] process started; reading live output...");
        try {
          try (BufferedReader reader = new BufferedReader(
              new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
              if (managedGraphicsLaunch && (line.startsWith("[jvn-frames] ") || line.startsWith("[jvn-workload] ")
                  || line.startsWith("[jvn-result] ") || line.startsWith("[jvn-cost] "))) {
                publish(line);
                continue;
              }
              boolean renderGraphLine = managedGraphicsLaunch && renderGraphCapture.accept(line);
              if (!line.isBlank() && !renderGraphLine) {
                if (fullOutput.length() < PROCESS_OUTPUT_PREFIX_LIMIT) fullOutput.append(line).append('\n');
                ProcessFailureText.rememberProcessOutput(recentOutput, line);
                lastOutput = HubText.compactMessage(line);
                publish(line);
              }
            }
          } catch (IOException e) {
            lastOutput = "Stream error: " + e.getMessage();
            publish("[hub] " + lastOutput);
          }
          return process.waitFor();
        } finally {
          if (managedGraphicsLaunch) renderGraphCapture.endSession();
        }
      }

      @Override protected void process(List<String> chunks) {
        if (graphics) {
          chunks.forEach(renderSession::accept);
          chunks = chunks.stream().filter(line -> !line.startsWith("[jvn-frames] ")).toList();
        }
        if (showingProcessHistory) {
          for (String line : chunks) {
            String event = HubProcessHistory.milestone(line);
            if (!event.isEmpty()) {
              processHistory.append(event);
              activityDetail.setText(HubText.compactMessage(event));
            }
          }
        } else {
          for (String line : chunks) {
            updateStepsFromOutput(label, line);
            if ("Update Engine".equals(label)) appendUpdateProgressOutput(line);
          }
          if (!chunks.isEmpty()) appendLog(chunks.getLast());
        }
      }

      @Override protected void done() {
        int exit;
        try {
          exit = get();
        } catch (Exception e) {
          exit = -1;
          lastOutput = "Task raised: " + e.getMessage();
        }
        if (graphics) {
          renderSession.finish(exit);
          if (launchPipelineOptions.diagnosticsEnabled() && !"Check Actual Renderer".equals(label)
              && launchPipelineOptions.equals(renderPipelineOptions) && !renderSession.backend.isBlank()) {
            disableRenderDiagnostics();
          }
        }
        boolean engineUpdate = "Update Engine".equals(label);
        if (engineUpdate) {
          runningProcess.set(null);
          refreshModeMenus();
        } else {
          release(label, exit);
        }
        if (exit == 0) {
          if (graphics && ("Check Actual Renderer".equals(label) || "Render Benchmark".equals(label)
              || !renderSession.backend.isBlank())) {
            String summary = renderSession.renderer();
            if (!renderSession.result.isBlank()) summary += "   ·   " + renderSession.result;
            if ("Render Benchmark".equals(label) && renderSession.result.isBlank()) summary += "   ·   Benchmark incomplete";
            processHistory.append(summary);
            setActivityDetail(summary);
          } else if (!showingProcessHistory && !lastOutput.isBlank()) {
            setActivityDetail(lastOutput);
          }
        } else {
          String failureSummary = ProcessFailureText.summarizeProcessFailure(fullOutput.toString(), recentOutput, lastOutput);
          if (!failureSummary.isBlank()) {
            appendLog("[hub] failure summary: " + failureSummary);
            setActivityDetail(failureSummary);
          } else if (!lastOutput.isBlank()) {
            setActivityDetail(lastOutput);
          }
        }
        // Update Engine touched the working tree — re-read on-disk state so
        // version and maintenance state reflect the new HEAD.
        if (engineUpdate && exit == 0) {
          verifyUpdateIntegration(fullOutput.toString().isBlank() ? lastOutput : fullOutput.toString());
        } else if (engineUpdate) {
          setButtonsEnabled(true);
          finishSteps(false, "Git could not integrate the engine update.");
          setStatus("Failed (exit " + exit + "): Update Engine", ACCENT_ERROR);
          if (updateEngineButton != null) updateEngineButton.setChecking(false);
          String output = fullOutput.toString().isBlank() ? lastOutput : fullOutput.toString();
          updateProgress(
              "Engine update failed",
              "Git did not integrate the update. The Hub will not relaunch.",
              "Integration status: failed\nGit exit code: " + exit + "\n\nGit output:\n"
                  + HubText.compactForDialog(output),
              false,
              UpdateDialogTone.DANGER);
          handleUpdateEngineFailure(exit, output);
        }
      }
    }.execute();
  }

  private void verifyUpdateIntegration(String gitOutput) {
    setButtonsEnabled(false);
    setStatus("Verifying engine integration", ACCENT_NEUTRAL);
    setActivity(
        "Verifying engine integration",
        "Checking the updated revision, upstream state, and Git operation state.",
        true,
        ACCENT_NEUTRAL);
    updateProgress(
        "Verifying the engine update",
        "Git completed. The Hub is checking whether the update was properly integrated.",
        "Git command: completed successfully\nIntegration verification: running",
        true,
        UpdateDialogTone.QUESTION);

    EngineUpdateReport.UpdateAttempt attempt = Optional.ofNullable(activeUpdateAttempt.get())
        .orElseGet(() -> new EngineUpdateReport.UpdateAttempt("unknown", "unknown", readDiskVersion(), System.nanoTime()));
    new SwingWorker<EngineUpdateReport.UpdateIntegrationResult, Void>() {
      @Override protected EngineUpdateReport.UpdateIntegrationResult doInBackground() {
        CommandResult revisionResult = checkout.runGit(List.of("git", "rev-parse", "--short", "HEAD"), 8);
        String afterRevision = revisionResult.exitCode() == 0
            ? HubText.firstNonBlank(revisionResult.output(), "unknown")
            : "unknown";
        CommandResult branchResult = checkout.runGit(List.of("git", "rev-parse", "--abbrev-ref", "HEAD"), 8);
        String branch = branchResult.exitCode() == 0
            ? HubText.firstNonBlank(branchResult.output(), attempt.branch())
            : attempt.branch();
        CommandResult behindResult = checkout.runGit(
            List.of("git", "rev-list", "--count", "HEAD.." + EngineCheckout.ENGINE_UPDATE_REMOTE_REF), 8);
        int behind = HubText.parseNonNegativeInt(behindResult.output(), -1);
        UpdatePreflight postflight = checkout.inspectUpdatePreflight();
        String afterVersion = readDiskVersion();
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - attempt.startedNanos());
        boolean integrated = EngineUpdateReport.updateProperlyIntegrated(
            revisionResult.exitCode(), behindResult.exitCode(), behind,
            postflight.statusUnavailable(), postflight.hasInterruptedGitOperation(), afterRevision);
        return new EngineUpdateReport.UpdateIntegrationResult(
            integrated,
            attempt.beforeRevision(),
            afterRevision,
            branch,
            attempt.beforeVersion(),
            afterVersion,
            behind,
            postflight,
            elapsedMillis,
            gitOutput);
      }

      @Override protected void done() {
        EngineUpdateReport.UpdateIntegrationResult result;
        try {
          result = get();
        } catch (Exception ex) {
          result = EngineUpdateReport.UpdateIntegrationResult.failed(attempt, gitOutput, HubText.exceptionMessage(ex));
        }
        refreshFromDisk();
        if (updateEngineButton != null) updateEngineButton.setChecking(false);
        String details = EngineUpdateReport.formatUpdateIntegrationDetails(result);
        if (!result.integrated()) {
          setButtonsEnabled(true);
          finishSteps(false, "Post-update integration checks did not pass.");
          setStatus("Update integration unverified", ACCENT_ERROR);
          setActivity(
              "Update integration unverified",
              "The Git command completed, but the updated checkout did not pass every safety check.",
              false,
              ACCENT_ERROR);
          updateProgress(
              "Engine update needs attention",
              "The Hub could not verify that the update was properly integrated, so it will not relaunch.",
              details,
              false,
              UpdateDialogTone.DANGER);
          checkIncomingUpdates(false);
          return;
        }

        finishSteps(true, "Update integrated and verified.");
        setStatus("Update integrated", ACCENT_GREEN);
        setActivity(
            "Engine update integrated",
            "All post-update checks passed. Relaunching the Hub with the updated code.",
            false,
            ACCENT_GREEN);
        updateProgress(
            "Engine update integrated",
            "The update passed every integration check. The Hub will now relaunch automatically.",
            details + "\n\nRelaunch status: preparing updated Hub",
            false,
            UpdateDialogTone.SUCCESS);
        javax.swing.Timer relaunchDelay = new javax.swing.Timer(1400, event -> {
          ((javax.swing.Timer) event.getSource()).stop();
          relaunchUpdatedHub(details);
        });
        relaunchDelay.setRepeats(false);
        relaunchDelay.start();
      }
    }.execute();
  }

  private void relaunchUpdatedHub(String integrationDetails) {
    List<String> command = hubRelaunchCommand(projectRoot, System.getProperty("os.name", ""));
    Path logFile = Paths.get(System.getProperty("user.home", "."), ".jvn", "logs", "hub-relaunch.log");
    Path readyFile = Paths.get(
        System.getProperty("user.home", "."),
        ".jvn",
        "run",
        "hub-relaunch-ready-" + ProcessHandle.current().pid() + "-" + System.nanoTime());
    updateProgress(
        "Relaunching JVN Engine Hub",
        "Building and starting the updated Hub. This window stays open until the replacement is ready.",
        integrationDetails + "\n\nRelaunch status: waiting for startup confirmation"
            + "\nCommand: " + HubCommands.quoteCommandForLog(command)
            + "\nRelaunch log: " + logFile,
        true,
        UpdateDialogTone.SUCCESS);

    new SwingWorker<HubRelaunchResult, Void>() {
      @Override protected HubRelaunchResult doInBackground() {
        try {
          Files.createDirectories(logFile.getParent());
          Files.createDirectories(readyFile.getParent());
          Files.deleteIfExists(readyFile);
          ProcessBuilder builder = new ProcessBuilder(command)
              .directory(projectRoot.toFile())
              .redirectErrorStream(true)
              .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile.toFile()));
          HubCommands.configurePackagedJava(builder);
          builder.environment().put("JVN_HUB_RELAUNCH_READY_FILE", readyFile.toString());
          Process replacement = builder.start();
          appendLog("[hub] replacement Hub command started: " + HubCommands.quoteCommandForLog(command));
          boolean detachedWindowsLauncher = System.getProperty("os.name", "")
              .toLowerCase(Locale.ROOT).contains("win");
          long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
          while (System.nanoTime() < deadline) {
            if (Files.isRegularFile(readyFile)) {
              Files.deleteIfExists(readyFile);
              return new HubRelaunchResult(true, "Replacement Hub confirmed its window is visible.");
            }
            if (!detachedWindowsLauncher && !replacement.isAlive()) {
              return new HubRelaunchResult(
                  false,
                  "Replacement process exited before startup confirmation (exit "
                      + replacement.exitValue() + ").");
            }
            Thread.sleep(100);
          }
          return new HubRelaunchResult(false, "Timed out waiting 45 seconds for startup confirmation.");
        } catch (InterruptedException ex) {
          Thread.currentThread().interrupt();
          return new HubRelaunchResult(false, "Interrupted while waiting for the replacement Hub.");
        } catch (IOException ex) {
          return new HubRelaunchResult(false, HubText.exceptionMessage(ex));
        }
      }

      @Override protected void done() {
        HubRelaunchResult result;
        try {
          result = get();
        } catch (Exception ex) {
          result = new HubRelaunchResult(false, HubText.exceptionMessage(ex));
        }
        if (!result.ready()) {
          setButtonsEnabled(true);
          setStatus("Hub relaunch failed", ACCENT_ERROR);
          setActivity(
              "Hub relaunch failed",
              "The engine update is integrated, but the replacement Hub did not confirm startup.",
              false,
              ACCENT_ERROR);
          updateProgress(
              "Engine updated; relaunch failed",
              "The update was properly integrated, but the Hub could not confirm an automatic relaunch.",
              integrationDetails + "\n\nRelaunch status: failed\nTechnical result: " + result.details()
                  + "\nCommand: " + HubCommands.quoteCommandForLog(command)
                  + "\nRelaunch log: " + logFile,
              false,
              UpdateDialogTone.WARNING);
          return;
        }

        updateProgress(
            "Relaunching JVN Engine Hub",
            "The updated Hub confirmed it is ready. This window is closing.",
            integrationDetails + "\n\nRelaunch status: confirmed\n" + result.details()
                + "\nRelaunch log: " + logFile,
            false,
            UpdateDialogTone.SUCCESS);
        shutdownInProgress = true;
        if (spinnerTimer.isRunning()) spinnerTimer.stop();
        javax.swing.Timer closeDelay = new javax.swing.Timer(350, event -> {
          ((javax.swing.Timer) event.getSource()).stop();
          frame.setVisible(false);
          frame.dispose();
          System.exit(0);
        });
        closeDelay.setRepeats(false);
        closeDelay.start();
      }
    }.execute();
  }

  private static void signalRelaunchReady() {
    String marker = System.getenv("JVN_HUB_RELAUNCH_READY_FILE");
    if (marker == null || marker.isBlank()) return;
    try {
      Path file = Paths.get(marker).toAbsolutePath().normalize();
      Path parent = file.getParent();
      if (parent != null) Files.createDirectories(parent);
      Files.writeString(file, "ready\n", StandardCharsets.UTF_8);
    } catch (IOException ignored) {
      // The previous Hub will keep running and report a confirmation timeout.
    }
  }

  static List<String> hubRelaunchCommand(Path projectRoot, String osName) {
    Path root = projectRoot.toAbsolutePath().normalize();
    String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
    if (os.contains("win")) {
      return List.of("cmd.exe", "/c", "start", "", root.resolve("jvn.bat").toString());
    }
    return List.of("bash", root.resolve("jvn").toString(), "--rebuild-launcher");
  }

  private void handleUpdateEngineFailure(int exitCode, String output) {
    if (safeModeEnabled) {
      recoverSafeModeUpdateFailure(output);
      return;
    }

    setActivity(
        "Update Engine failed",
        EngineUpdateReport.friendlyUpdateFailureSummary(output, UpdatePreflight.empty())
            + " Enable Safe Mode to recover the checkout automatically.",
        false,
        ACCENT_ERROR);

    new SwingWorker<UpdatePreflight, Void>() {
      @Override protected UpdatePreflight doInBackground() {
        return checkout.inspectUpdatePreflight();
      }

      @Override protected void done() {
        UpdatePreflight preflight = UpdatePreflight.empty();
        try {
          preflight = get();
        } catch (Exception ignored) {
          // reason: best-effort post-failure diagnosis; the raw failure message is still shown
        }
        if (preflight != null && preflight.hasInterruptedGitOperation()) {
          int choice = showUpdateDialog(
              "Update Engine Needs Recovery",
              "Git was left in an unfinished update state.",
              "Safe Mode can abort the unfinished Git operation, re-check the checkout, and let the user retry without staying stuck in a failure loop.\n\n"
                  + EngineUpdateReport.friendlyUpdateFailureSummary(output, preflight)
                  + "\n\n"
                  + preflight.summary(),
              new String[]{"Recover in Safe Mode", "Close"},
              UpdateDialogTone.WARNING);
          if (choice == 0) {
            setSafeModeEnabled(true);
            recoverSafeModeUpdateFailure(output);
          }
        } else {
          showUpdateFailureDialog("Update Engine Failed", output, preflight);
        }
      }
    }.execute();
  }

  private void recoverSafeModeUpdateFailure(String output) {
    if (runningProcess.get() != null) {
      appendLog("[hub] Safe Mode recovery is waiting for the running process to finish.");
      return;
    }
    setStatus("Safe Mode recovering update", ACCENT_SAFE);
    updateProgress(
        "Recovering the engine checkout",
        "Safe Mode is removing interrupted Git state before another update attempt.",
        "Integration status: not integrated\nRecovery status: running\n\nSource details:\n"
            + HubText.compactForDialog(output),
        true,
        UpdateDialogTone.WARNING);
    startSteps("Safe Mode Update Recovery");
    setActivity(
        "Recovering failed update",
        "Safe Mode is aborting unfinished Git operations and checking whether the checkout is stable.",
        true,
        ACCENT_SAFE);
    advanceStep("Aborting interrupted Git operation.");

    new SwingWorker<EngineUpdateReport.UpdateRecoveryResult, String>() {
      @Override protected EngineUpdateReport.UpdateRecoveryResult doInBackground() {
        CommandResult abort = checkout.abortInterruptedGitOperations();
        publish(abort.exitCode() == 0
            ? "[hub] Safe Mode recovery: interrupted Git operations aborted."
            : "[hub] Safe Mode recovery: abort failed.");
        if (abort.exitCode() != 0) {
          return new EngineUpdateReport.UpdateRecoveryResult(false, abort, UpdatePreflight.empty(), output);
        }
        UpdatePreflight preflight = checkout.inspectUpdatePreflight();
        return new EngineUpdateReport.UpdateRecoveryResult(true, abort, preflight, output);
      }

      @Override protected void process(List<String> chunks) {
        if (!chunks.isEmpty()) {
          appendLog(chunks.get(chunks.size() - 1));
        }
      }

      @Override protected void done() {
        EngineUpdateReport.UpdateRecoveryResult result;
        try {
          result = get();
        } catch (Exception ex) {
          result = new EngineUpdateReport.UpdateRecoveryResult(
              false,
              new CommandResult(-1, HubText.exceptionMessage(ex)),
              UpdatePreflight.empty(),
              output);
        }

        if (result.ok()) {
          advanceToStep(2, "Checkout state re-checked.");
          finishSteps(true, "Safe Mode returned Git to a stable checkout.");
          setStatus("Safe Mode recovered update", ACCENT_SAFE);
          setActivity(
              "Safe Mode recovered update",
              EngineUpdateReport.recoverySummary(result),
              false,
              ACCENT_SAFE);
          updateProgress(
              "Engine checkout recovered",
              "Git is stable again. The previous update was not integrated; you can now retry it.",
              "Integration status: not integrated\nRecovery status: complete\n"
                  + EngineUpdateReport.recoverySummary(result),
              false,
              UpdateDialogTone.SUCCESS);
          showSafeModeRecoveryDialog(result);
        } else {
          finishSteps(false, "Safe Mode could not recover the checkout automatically.");
          setStatus("Safe Mode recovery failed", ACCENT_ERROR);
          setActivity(
              "Safe Mode recovery failed",
              HubText.compactMessage(result.abortResult() != null ? result.abortResult().output() : ""),
              false,
              ACCENT_ERROR);
          updateProgress(
              "Engine checkout recovery failed",
              "The update was not integrated and Git still needs manual attention.",
              "Integration status: not integrated\nRecovery status: failed\n"
                  + EngineUpdateReport.recoverySummary(result),
              false,
              UpdateDialogTone.DANGER);
          showManualRecoveryDialog(result);
        }
      }
    }.execute();
  }

  private void showSafeModeRecoveryDialog(EngineUpdateReport.UpdateRecoveryResult result) {
    UpdatePreflight preflight = result != null ? result.preflight() : UpdatePreflight.empty();
    String details = EngineUpdateReport.recoverySummary(result);
    if (preflight != null && preflight.statusUnavailable()) {
      details += "\n\nGit status check:\n" + preflight.statusError();
    } else if (preflight != null && (preflight.hasChanges() || preflight.hasInterruptedGitOperation())) {
      details += "\n\nCurrent checkout state:\n" + preflight.summary();
    }
    details += "\n\nOriginal failure:\n" + HubText.compactForDialog(result != null ? result.sourceOutput() : "");

    int choice = showUpdateDialog(
        "Safe Mode Recovery Complete",
        "The checkout is no longer stuck in an interrupted Git operation.",
        details,
        new String[]{"Retry Update", "Close"},
        UpdateDialogTone.QUESTION);
    if (choice == 0) {
      updateEngine();
    }
  }

  private void showUpdateFailureDialog(String title, String output, UpdatePreflight preflight) {
    String details = EngineUpdateReport.friendlyUpdateFailureSummary(output, preflight)
        + "\n\n"
        + (preflight != null && (preflight.hasChanges() || preflight.hasInterruptedGitOperation())
            ? "Current checkout state:\n" + preflight.summary() + "\n\n"
            : "")
        + "Git output:\n"
        + HubText.compactForDialog(output);
    showUpdateDialog(
        title,
        "Update Engine could not complete.",
        details,
        new String[]{"Close"},
        UpdateDialogTone.WARNING);
  }

  private void showManualRecoveryDialog(EngineUpdateReport.UpdateRecoveryResult result) {
    String output = result != null && result.abortResult() != null ? result.abortResult().output() : "";
    String details = "Safe Mode could not abort the interrupted Git operation automatically.\n\n"
        + "Open a terminal in the engine folder and run:\n\n"
        + "git status\n"
        + "git rebase --abort\n"
        + "git merge --abort\n"
        + "git cherry-pick --abort\n"
        + "git revert --abort\n\n"
        + "Then retry Update Engine. If those abort commands report that no operation is in progress, send the git status output.\n\n"
        + "Git output:\n"
        + HubText.compactForDialog(output);
    showUpdateDialog(
        "Manual Git Recovery Needed",
        "The Hub could not safely recover the engine checkout.",
        details,
        new String[]{"Close"},
        UpdateDialogTone.DANGER);
  }

  private static boolean isGradleWrapperCommand(List<String> command) {
    if (command.isEmpty()) return false;
    Path executable = Path.of(command.get(0)).getFileName();
    if (executable == null) return false;
    String name = executable.toString();
    return name.equals("gradlew") || name.equals("gradlew.bat");
  }

  private static boolean isPackagedGradleHome(Path gradleHome) {
    return Files.isDirectory(gradleHome)
        && Files.isRegularFile(gradleHome.resolve(PACKAGED_GRADLE_CACHE_MARKER_FILE));
  }

  private void cancelRunning() {
    Process p = runningProcess.get();
    if (p == null) {
      appendLog("[hub] no task is running.");
      return;
    }
    appendLog("[hub] cancelling current task...");
    setActivity("Cancelling task", "Stopping the running process.", true, ACCENT_ERROR);
    p.descendants().forEach(ProcessHandle::destroy);
    p.destroy();
  }

  private void confirmAndExit() {
    if (shutdownInProgress) return;
    shutdownInProgress = true;
    HubLifecycleSplash splash = HubLifecycleSplash.shutdown(
        "Verifying tasks and engine state...");
    splash.showCentered();
    Process p = runningProcess.get();
    if (p != null) {
      appendLog("[hub] cancelling running task before exit...");
      setActivity("Cancelling task", "Closing the hub after the process stops.", true, ACCENT_ERROR);
      p.descendants().forEach(ProcessHandle::destroy);
      p.destroy();
    }
    if (spinnerTimer.isRunning()) spinnerTimer.stop();
    frame.setVisible(false);
    new Thread(() -> {
      if (p != null) {
        try {
          p.waitFor(650, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {
          Thread.currentThread().interrupt();
        }
      }
      SwingUtilities.invokeLater(() -> splash.completeShutdown(
          () -> {
            frame.dispose();
            System.exit(0);
          }));
    }, "jvn-hub-shutdown").start();
  }

  // --- Helpers ---------------------------------------------------------------

  private void setButtonsEnabled(boolean enabled) {
    SwingUtilities.invokeLater(() -> actionButtons.forEach(b -> b.setEnabled(enabled)));
  }

  private void setStatus(String text, Color color) {
    SwingUtilities.invokeLater(() -> {
      statusLabel.setText(text);
      statusLabel.setToolTipText(text);
      statusLabel.setForeground(color != null ? color : TEXT_SOFT);
    });
  }

  private void appendLog(String line) {
    if (line == null) return;
    setActivityDetail(HubText.compactMessage(line));
  }

  private void setActivity(String title, String detail, boolean spinning, Color tone) {
    SwingUtilities.invokeLater(() -> {
      activityTitle.setText(HubText.compactMessage(title));
      activityTitle.setForeground(tone != null ? tone : TEXT_PRIMARY);
      activityDetail.setText(HubText.compactMessage(detail));
      activitySpinner.setActive(spinning);
      activityPanel.setTone(tone != null ? tone : ACCENT_NEUTRAL, spinning || runningProcess.get() != null);
      if (spinning && !spinnerTimer.isRunning()) {
        spinnerTimer.start();
      } else if (!spinning && spinnerTimer.isRunning()) {
        spinnerTimer.stop();
      }
    });
  }

  private void setActivityDetail(String detail) {
    SwingUtilities.invokeLater(() -> activityDetail.setText(HubText.compactMessage(detail)));
  }

  private void startSteps(String label) {
    List<String> steps = stepsForAction(label);
    SwingUtilities.invokeLater(() -> {
      showingProcessHistory = false;
      activityLayout.show(activityViews, "steps");
      activeStepLabel = label == null ? "" : label.trim();
      activeStepIndex = steps.isEmpty() ? -1 : 0;
      activitySteps.setSteps(steps);
      if (activeStepIndex >= 0) activitySteps.setStatus(activeStepIndex, StepStatus.RUNNING);
      updateActivityProgressFill();
    });
  }

  private void completeCurrentStep(String detail) {
    SwingUtilities.invokeLater(() -> {
      if (activeStepIndex >= 0) activitySteps.setStatus(activeStepIndex, StepStatus.DONE);
      if (detail != null && !detail.isBlank()) activityDetail.setText(HubText.compactMessage(detail));
      updateActivityProgressFill();
    });
  }

  private void advanceStep(String detail) {
    SwingUtilities.invokeLater(() -> {
      if (activeStepIndex >= 0) activitySteps.setStatus(activeStepIndex, StepStatus.DONE);
      int next = Math.max(0, activeStepIndex + 1);
      if (next < activitySteps.stepCount()) {
        activeStepIndex = next;
        activitySteps.setStatus(activeStepIndex, StepStatus.RUNNING);
      }
      if (detail != null && !detail.isBlank()) activityDetail.setText(HubText.compactMessage(detail));
      updateActivityProgressFill();
    });
  }

  private void advanceToStep(int targetIndex, String detail) {
    SwingUtilities.invokeLater(() -> {
      if (activitySteps.stepCount() == 0) return;
      int target = Math.max(0, Math.min(targetIndex, activitySteps.stepCount() - 1));
      if (activeStepIndex < 0) activeStepIndex = 0;
      if (target > activeStepIndex) {
        for (int i = activeStepIndex; i < target; i++) {
          activitySteps.setStatus(i, StepStatus.DONE);
        }
        activeStepIndex = target;
        activitySteps.setStatus(activeStepIndex, StepStatus.RUNNING);
      }
      if (detail != null && !detail.isBlank()) activityDetail.setText(HubText.compactMessage(detail));
      updateActivityProgressFill();
    });
  }

  private void finishSteps(boolean success, String detail) {
    SwingUtilities.invokeLater(() -> {
      int count = activitySteps.stepCount();
      if (count > 0) {
        for (int i = 0; i < count; i++) {
          StepStatus status = success ? StepStatus.DONE : (i == activeStepIndex ? StepStatus.FAILED : activitySteps.statusAt(i));
          if (!success && i > activeStepIndex && activitySteps.statusAt(i) == StepStatus.PENDING) {
            status = StepStatus.PENDING;
          }
          activitySteps.setStatus(i, status);
        }
      }
      activeStepIndex = -1;
      activeStepLabel = "";
      if (detail != null && !detail.isBlank()) activityDetail.setText(HubText.compactMessage(detail));
      activityPanel.setProgress(success ? 1.0 : Math.max(activityPanel.progress(), activitySteps.progressFraction()));
      activityPanel.setTone(success ? ACCENT_GREEN : ACCENT_ERROR, false);
    });
  }

  private void updateActivityProgressFill() {
    activityPanel.setProgress(activitySteps.progressFraction());
  }

  private List<String> stepsForAction(String label) {
    String key = label == null ? "" : label.trim().toLowerCase(Locale.ROOT);
    return switch (key) {
      case "build shortcuts" -> List.of(
          "Detect operating system",
          "Find shortcut installer",
          "Prepare installer command",
          "Start installer process",
          "Create application entries",
          "Verify shortcut install");
      case "update engine" -> List.of(
          "Inspect local Git state",
          "Prepare update command",
          "Fetch upstream changes",
          "Rebase local checkout",
          "Refresh version metadata",
          "Reload engine state");
      case "clean before update" -> List.of(
          "Inspect local files",
          "Select safe clean command",
          "Restore tracked build output",
          "Remove generated files",
          "Confirm clean checkout");
      case "safe mode update recovery" -> List.of(
          "Inspect failed update",
          "Abort interrupted Git operation",
          "Re-check checkout state",
          "Present recovery options");
      default -> List.of(
          "Read action request",
          "Resolve engine workspace",
          "Prepare command",
          "Start background process",
          "Read process output",
          "Finalize result");
    };
  }

  private void updateStepsFromOutput(String label, String rawLine) {
    if (rawLine == null || rawLine.isBlank()) return;
    String line = rawLine.trim();
    String lower = line.toLowerCase(Locale.ROOT);
    String key = label == null ? "" : label.trim().toLowerCase(Locale.ROOT);

    if (key.equals("update engine")) {
      if (lower.contains("fetch") || lower.contains("from ")) {
        advanceToStep(2, "Fetching upstream changes.");
      } else if (lower.contains("rebas") || lower.contains("updating") || lower.contains("fast-forward")) {
        advanceToStep(3, "Applying engine update.");
      }
    } else if (key.equals("build shortcuts")) {
      if (lower.contains("install") || lower.contains("shortcut") || lower.contains("application")) {
        advanceToStep(4, "Creating OS shortcuts.");
      }
    } else if (key.equals("clean before update")) {
      if (lower.contains("restore")) {
        advanceToStep(2, "Restoring tracked build output.");
      } else if (lower.contains("clean") || lower.contains("remov")) {
        advanceToStep(3, "Removing generated files.");
      }
    }
  }

  private void checkIncomingUpdates(boolean fetchFirst) {
    if (updateEngineButton == null) return;
    if (!HubVersion.isRunningFromSource() && !Files.isDirectory(projectRoot.resolve(".git"))) {
      updateEngineButton.setToolTipText("Browse installers and previous versions. Projects stay in place.");
      if (!fetchFirst || !updateCheckRunning.compareAndSet(false, true)) return;
      new SwingWorker<String, Void>() {
        @Override protected String doInBackground() throws Exception {
          return DesktopReleases.newerVersion(SOURCE_REPOSITORY_URL, HubVersion.VERSION);
        }

        @Override protected void done() {
          updateCheckRunning.set(false);
          try {
            String newer = get();
            if (newer != null) {
              updateEngineButton.setText("Get v" + newer);
              updateEngineButton.setToolTipText("Open the release list to install v" + newer
                  + " or restore an earlier version.");
              appendLog("[hub] Engine " + newer + " is available.");
            }
          } catch (Exception ignored) {
            appendLog("[hub] Release check unavailable. Installed tools remain available offline.");
          }
        }
      }.execute();
      return;
    }
    if (!Files.isDirectory(projectRoot.resolve(".git"))) {
      lastKnownIncoming = -1;
      updateEngineButton.setIncomingCount(-1);
      return;
    }
    if (!HubCommands.commandExists("git")) {
      lastKnownIncoming = -1;
      updateEngineButton.setIncomingCount(-1);
      return;
    }
    if (!updateCheckRunning.compareAndSet(false, true)) return;

    updateEngineButton.setChecking(true);
    refreshModeMenus();
    new SwingWorker<Integer, Void>() {
      @Override protected Integer doInBackground() {
        if (fetchFirst) {
          checkout.runGit(List.of("git", "fetch", "--quiet", "--prune", "--no-tags", EngineCheckout.ENGINE_UPDATE_REMOTE, EngineCheckout.ENGINE_UPDATE_FETCH_REFSPEC), 45);
        }
        CommandResult result = checkout.runGit(List.of("git", "rev-list", "--count", "HEAD.." + EngineCheckout.ENGINE_UPDATE_REMOTE_REF), 10);
        if (result.exitCode() != 0) return -1;
        try {
          return Math.max(0, Integer.parseInt(result.output().strip()));
        } catch (NumberFormatException e) {
          return -1;
        }
      }

      @Override protected void done() {
        updateCheckRunning.set(false);
        int count = -1;
        try {
          count = get();
        } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
          // Keep the badge hidden when Git cannot report an upstream count.
        }
        lastKnownIncoming = count;
        updateEngineButton.setIncomingCount(count);
        refreshModeMenus();
      }
    }.execute();
  }

  private record UpdatePreflightInspection(UpdatePreflight preflight, EngineUpdateReport.UpdateAttempt attempt) {}

  private record HubRelaunchResult(boolean ready, String details) {}

  private enum UpdatePreflightAction {
    CLEAN_AND_UPDATE,
    CANCEL
  }

  private String gradleCommand() {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    String name = os.contains("win") ? "gradlew.bat" : "gradlew";
    Path wrapper = projectRoot.resolve(name);
    return wrapper.toAbsolutePath().toString();
  }

  private String windowsPowerShellCommand() {
    if (HubCommands.commandExists("pwsh")) return "pwsh";
    for (String envName : List.of("SystemRoot", "WINDIR")) {
      String root = System.getenv(envName);
      if (root == null || root.isBlank()) continue;
      Path candidate = Paths.get(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
      if (Files.isRegularFile(candidate)) return candidate.toAbsolutePath().toString();
    }
    return "powershell.exe";
  }

  private int readRequiredJavaVersion() {
    String raw = readGradleProperty("javaVersion");
    if (raw == null || raw.isBlank()) return -1;
    try {
      return Integer.parseInt(raw.trim());
    } catch (NumberFormatException ignored) {
// reason: malformed numeric text input; caller uses fallback value
      return -1;
    }
  }

  private String readGradleProperty(String key) {
    if (key == null || key.isBlank()) return null;
    Path props = projectRoot.resolve("gradle.properties");
    if (!Files.isRegularFile(props)) return null;
    Properties p = new Properties();
    try (InputStream in = Files.newInputStream(props)) {
      p.load(in);
      return p.getProperty(key);
    } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
      return null;
    }
  }

  private static int parseJavaMajor(String version) {
    if (version == null || version.isBlank()) return -1;
    String v = version.trim();
    try {
      if (v.startsWith("1.")) {
        int dot = v.indexOf('.', 2);
        return Integer.parseInt(dot > 0 ? v.substring(2, dot) : v.substring(2));
      }
      int end = 0;
      while (end < v.length() && Character.isDigit(v.charAt(end))) end++;
      return end == 0 ? -1 : Integer.parseInt(v.substring(0, end));
    } catch (NumberFormatException ignored) {
// reason: malformed numeric text input; caller uses fallback value
      return -1;
    }
  }

  private enum CheckStatus {
    PASS(ACCENT_GREEN, CommandIcon.Kind.CHECK),
    WARN(ACCENT_NEUTRAL, CommandIcon.Kind.WARNING),
    FAIL(ACCENT_ERROR, CommandIcon.Kind.ERROR),
    INFO(TEXT_MUTED, CommandIcon.Kind.ABOUT);

    private final Color color;
    private final CommandIcon.Kind icon;

    CheckStatus(Color color, CommandIcon.Kind icon) {
      this.color = color;
      this.icon = icon;
    }

    Color color() { return color; }
    CommandIcon.Kind icon() { return icon; }
  }

  private record HealthCheck(CheckStatus status, String title, String summary, String details) {}

  /**
   * Live version lookup: read {@code gradle.properties} from disk so an Update
   * Engine pull surfaces a bumped {@code jvnVersion} without rebuilding. Falls
   * back to the build-time classpath resource if the file is unreadable.
   */
  private String readDiskVersion() {
    Path props = projectRoot.resolve("gradle.properties");
    if (Files.isRegularFile(props)) {
      Properties p = new Properties();
      try (InputStream in = Files.newInputStream(props)) {
        p.load(in);
        String v = p.getProperty("jvnVersion");
        if (v != null && !v.isBlank()) return v.trim();
      } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
        // fall through
      }
    }
    return HubVersion.VERSION;
  }

  /** Re-reads engine metadata from disk and refreshes the Hub UI on the EDT. */
  private void refreshFromDisk() {
    String newVersion = readDiskVersion();
    RenderPipelineSettings.Mode refreshedPipeline =
        RenderPipelineSettings.load(renderPipelinePreferencesFile);
    RenderPipelineSettings.Options refreshedRenderOptions =
        RenderPipelineSettings.loadOptions(renderPipelineTuningFile);
    ProjectIconThemeSettings.Options refreshedProjectIcons =
        ProjectIconThemeSettings.load(projectIconSettingsFile);
    SwingUtilities.invokeLater(() -> {
      renderPipelineMode = refreshedPipeline;
      renderPipelineOptions = refreshedRenderOptions;
      projectIconOptions = refreshedProjectIcons;
      versionLabel.setText(HubVersion.formatVersionLabel(newVersion));
      appendLog("[hub] refresh: engine version " + newVersion + ".");
      frame.setJMenuBar(buildMenuBar());
      frame.revalidate();
      frame.repaint();
    });
  }

  private static Path resolveProjectRoot(String[] args) {
    // 1. Explicit override from args.
    for (int i = 0; i < args.length - 1; i++) {
      if ("--project-root".equals(args[i])) return Paths.get(args[i + 1]).toAbsolutePath();
    }
    // 2. System property set by the :hub:run Gradle task.
    String prop = System.getProperty("jvn.projectRoot");
    if (prop != null && !prop.isBlank()) return Paths.get(prop).toAbsolutePath();
    // 3. Walk up from CWD looking for gradlew + settings.gradle.kts.
    Path cwd = Paths.get(".").toAbsolutePath().normalize();
    Path probe = cwd;
    for (int i = 0; i < 8 && probe != null; i++) {
      if (looksLikeProjectRoot(probe)) return probe;
      probe = probe.getParent();
    }
    return cwd;
  }

  static boolean hasArgument(String[] args, String expected) {
    if (args == null || expected == null || expected.isBlank()) return false;
    for (String argument : args) {
      if (expected.equalsIgnoreCase(argument == null ? "" : argument.trim())) return true;
    }
    return false;
  }

  private static boolean looksLikeProjectRoot(Path dir) {
    return Files.isRegularFile(dir.resolve("gradlew"))
        || Files.isRegularFile(dir.resolve("gradlew.bat"))
        || Files.isRegularFile(dir.resolve("settings.gradle.kts"))
        || Files.isDirectory(dir.resolve(".git"));
  }

  // ===========================================================================
  //  Nested UI primitives: flat neutral button, vector icons, scrollbar UI.
  // ===========================================================================

  private final class UpdateProgressDialog {
    private final JDialog dialog = new JDialog(frame, "Update Engine", false);
    private final JLabel iconLabel = new JLabel();
    private final JLabel titleLabel = new JLabel();
    private final JTextArea messageArea = dialogText("", TEXT_SOFT, 12f, Font.BOLD);
    private final JTextArea detailArea = dialogText("", LOG_TEXT, 11f, Font.PLAIN);
    private final JProgressBar progress = new JProgressBar();
    private UpdateDialogTone tone = UpdateDialogTone.QUESTION;

    UpdateProgressDialog() {
      dialog.setUndecorated(true);
      dialog.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);

      JPanel card = new JPanel(new BorderLayout(0, ui(14)));
      card.setBackground(PANEL_BG);
      card.setBorder(uiPadding(18, 20, 18, 20));

      JPanel header = new JPanel(new BorderLayout(ui(14), 0));
      header.setOpaque(false);
      iconLabel.setIcon(uiIcon(tone.icon, 34));
      header.add(iconLabel, BorderLayout.WEST);

      JPanel titleStack = new JPanel();
      titleStack.setOpaque(false);
      titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
      titleLabel.setForeground(TEXT_PRIMARY);
      titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, uiFont(17f)));
      titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
      messageArea.setAlignmentX(Component.LEFT_ALIGNMENT);
      messageArea.setBorder(uiPadding(4, 0, 0, 0));
      titleStack.add(titleLabel);
      titleStack.add(messageArea);
      header.add(titleStack, BorderLayout.CENTER);

      JButton hide = iconOnlyButton(uiIcon(CommandIcon.Kind.CLOSE, 12));
      hide.setToolTipText("Hide update details");
      hide.addActionListener(e -> dialog.setVisible(false));
      header.add(hide, BorderLayout.EAST);
      card.add(header, BorderLayout.NORTH);

      detailArea.setBorder(uiPadding(10, 12, 10, 12));
      JScrollPane scroll = new JScrollPane(detailArea);
      scroll.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
      scroll.setBackground(BG);
      scroll.getViewport().setBackground(BG);
      scroll.setPreferredSize(uiDimension(540, 155));
      styleScrollBar(scroll.getVerticalScrollBar());
      styleScrollBar(scroll.getHorizontalScrollBar());
      card.add(scroll, BorderLayout.CENTER);

      progress.setIndeterminate(true);
      progress.setBorderPainted(false);
      progress.setBackground(BG);
      progress.setForeground(tone.primaryColor());
      progress.setPreferredSize(uiDimension(540, 5));
      card.add(progress, BorderLayout.SOUTH);

      dialog.setContentPane(card);
      applyTone(tone);
      dialog.pack();
      dialog.setMinimumSize(uiDimension(620, 300));
    }

    boolean isDisplayable() {
      return dialog.isDisplayable();
    }

    void showCentered() {
      if (!dialog.isVisible()) {
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
      }
      dialog.toFront();
    }

    void begin(String title, String message, String details) {
      update(title, message, details, true, UpdateDialogTone.QUESTION);
      showCentered();
    }

    void update(String title, String message, String details, boolean running, UpdateDialogTone nextTone) {
      titleLabel.setText(HubText.firstNonBlank(title, "Update Engine"));
      messageArea.setText(message == null ? "" : message);
      detailArea.setText(details == null ? "" : details);
      detailArea.setCaretPosition(0);
      progress.setIndeterminate(running);
      progress.setVisible(running);
      applyTone(nextTone == null ? UpdateDialogTone.QUESTION : nextTone);
      dialog.pack();
    }

    void appendTechnicalLine(String line) {
      if (line == null || line.isBlank()) return;
      String text = detailArea.getText();
      String updated = text + (text.isBlank() ? "" : "\n") + line.strip();
      if (updated.length() > 12000) updated = updated.substring(updated.length() - 12000);
      detailArea.setText(updated);
      detailArea.setCaretPosition(detailArea.getDocument().getLength());
    }

    private void applyTone(UpdateDialogTone nextTone) {
      tone = nextTone;
      dialog.getRootPane().setBorder(BorderFactory.createLineBorder(tone.borderColor(), 1));
      iconLabel.setIcon(uiIcon(tone.icon, 34));
      progress.setForeground(tone.primaryColor());
    }
  }

  private enum UpdateDialogTone {
    QUESTION(ACCENT_NEUTRAL, BORDER_NEUTRAL, CommandIcon.Kind.UPDATE),
    SUCCESS(ACCENT_GREEN, Color.decode("#376347"), CommandIcon.Kind.CHECK),
    WARNING(Color.decode("#d7b56d"), Color.decode("#6d5830"), CommandIcon.Kind.WARNING),
    DANGER(ACCENT_ERROR, Color.decode("#6d3440"), CommandIcon.Kind.ERROR);

    private final Color primary;
    private final Color border;
    private final CommandIcon.Kind icon;

    UpdateDialogTone(Color primary, Color border, CommandIcon.Kind icon) {
      this.primary = primary;
      this.border = border;
      this.icon = icon;
    }

    Color primaryColor() {
      return primary;
    }

    Color borderColor() {
      return border;
    }
  }

  private final class HubPerformancePanel extends JPanel {
    private final JLabel cpuValue = metricValue();
    private final JLabel heapValue = metricValue();
    private final JLabel threadsValue = metricValue();
    private final JLabel activityValue = metricValue();
    private final JLabel engineValue = new JLabel();
    private final HubChart graph = new HubChart();
    private final HubCpuMeter cpuMeter = new HubCpuMeter();
    private long previousCollections = -1;
    private final JPanel header = new JPanel(new BorderLayout());
    private final JPanel metricsSafeArea = new JPanel(new BorderLayout());
    private final String revision = checkout.readGitValue(List.of("git", "rev-parse", "--short", "HEAD"), "unknown");
    private final javax.swing.Timer refreshTimer = new javax.swing.Timer(1000, event -> refreshMetrics());
    private boolean graphVisible;
    private boolean chipsVisible;

    HubPerformancePanel() {
      super(new BorderLayout(0, ui(3)));
      setBackground(PANEL_BG);
      setBorder(BorderFactory.createCompoundBorder(
          BorderFactory.createLineBorder(BORDER_NEUTRAL),
          uiPadding(9, 12, 10, 12)));

      engineValue.setForeground(TEXT_MUTED);
      engineValue.setFont(engineValue.getFont().deriveFont(Font.PLAIN, uiFont(9f)));
      engineValue.setHorizontalAlignment(SwingConstants.RIGHT);

      header.setOpaque(false);
      header.add(engineValue, BorderLayout.CENTER);
      add(header, BorderLayout.NORTH);

      add(graph, BorderLayout.CENTER);

      JPanel metrics = new JPanel(new GridLayout(1, 4, ui(8), 0));
      metrics.setOpaque(false);
      metrics.add(graph.connect(metric("CPU", cpuValue), Metric.CPU));
      metrics.add(graph.connect(metric("JVM heap", heapValue), Metric.HEAP));
      metrics.add(metric("Threads", threadsValue));
      metrics.add(graph.connect(metric("Hub task", activityValue), Metric.TASK));
      metrics.setMinimumSize(new Dimension(0, ui(24)));
      metrics.setPreferredSize(new Dimension(0, ui(24)));
      metricsSafeArea.setOpaque(false);
      metricsSafeArea.setBorder(BorderFactory.createEmptyBorder(0, 0, ui(3), 0));
      metricsSafeArea.add(metrics, BorderLayout.CENTER);
      add(metricsSafeArea, BorderLayout.SOUTH);
      setPreferredSize(new Dimension(0, ui(128)));
      applyVisibility(performanceGraphVisible, performanceChipsVisible);
      refreshMetrics();
    }

    void applyVisibility(boolean showGraph, boolean showChips) {
      graphVisible = showGraph;
      chipsVisible = showChips;
      boolean monitorVisible = showGraph || showChips;
      graph.setVisible(showGraph);
      if (!showGraph) graph.closeDetails();
      metricsSafeArea.setVisible(showChips);
      header.setVisible(monitorVisible);
      setVisible(monitorVisible);
      int preferredHeight = showGraph ? (showChips ? 128 : 98) : (showChips ? 52 : 0);
      setPreferredSize(new Dimension(0, ui(preferredHeight)));
      if (monitorVisible && isDisplayable()) {
        refreshMetrics();
        refreshTimer.start();
      } else {
        refreshTimer.stop();
      }
      revalidate();
      repaint();
      if (getParent() != null) {
        getParent().revalidate();
        getParent().repaint();
      }
    }

    @Override
    public void addNotify() {
      super.addNotify();
      refreshMetrics();
      if (graphVisible || chipsVisible) refreshTimer.start();
    }

    @Override
    public void removeNotify() {
      refreshTimer.stop();
      super.removeNotify();
    }

    private void refreshMetrics() {
      if (!graphVisible && !chipsVisible) return;
      Runtime runtime = Runtime.getRuntime();
      long heapUsed = runtime.totalMemory() - runtime.freeMemory();
      long heapMax = runtime.maxMemory();
      boolean active = runningProcess.get() != null;
      if (chipsVisible) {
        heapValue.setText(formatBytes(heapUsed) + " / " + formatBytes(heapMax));
        threadsValue.setText(Integer.toString(ManagementFactory.getThreadMXBean().getThreadCount()));
        activityValue.setText(active ? statusLabel.getText() : "Idle");
        activityValue.setForeground(active ? ACCENT_GREEN : TEXT_SOFT);
      }

      double cpuLoad = cpuMeter.sample();
      if (chipsVisible) {
        cpuValue.setText(cpuLoad >= 0.0 ? String.format(Locale.ROOT, cpuLoad > 0 && cpuLoad < .01 ? "%.2f%%" : "%.0f%%", cpuLoad * 100.0) : "--");
      }

      long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000L;
      String updates = lastKnownIncoming > 0
          ? lastKnownIncoming + " incoming"
          : lastKnownIncoming == 0 ? "up to date" : "updates unknown";
      engineValue.setText(EngineCheckout.resolveBranch(projectRoot) + " @ " + revision + "  ·  " + updates
          + "  ·  uptime " + formatUptime(uptimeSeconds));
      long collections = -1;
      for (var collector : ManagementFactory.getGarbageCollectorMXBeans()) {
        long count = collector.getCollectionCount();
        if (count >= 0) collections = Math.max(0, collections) + count;
      }
      long delta = collections < 0 ? -1 : previousCollections < 0 ? 0
          : Math.max(0, collections - previousCollections);
      previousCollections = collections;
      graph.push(new PerformanceChart.Sample(PerformanceChart.now(), cpuLoad, heapUsed / 1048576.0,
          heapMax / 1048576.0, active ? 1 : 0, 1, delta));
    }

    private static JPanel metric(String name, JLabel value) {
      JPanel chip = new JPanel(new BorderLayout(ui(6), 0)) {
        @Override protected void paintComponent(Graphics graphics) {
          Graphics2D g = (Graphics2D) graphics.create();
          try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(chromePaint(getHeight(), PANEL_BG_TOP, BG_TOP));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), ui(5), ui(5));
            g.setColor(isFocusOwner() ? FOCUS_RING : BORDER_NEUTRAL);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ui(5), ui(5));
          } finally {
            g.dispose();
          }
        }
      };
      chip.setOpaque(false);
      chip.setBorder(uiPadding(2, 7, 2, 7));
      JLabel label = new JLabel(name);
      label.setForeground(TEXT_MUTED);
      label.setFont(label.getFont().deriveFont(Font.BOLD, uiFont(8f)));
      chip.add(label, BorderLayout.WEST);
      value.setHorizontalAlignment(SwingConstants.RIGHT);
      chip.add(value, BorderLayout.EAST);
      return chip;
    }

    private static JLabel metricValue() {
      JLabel value = new JLabel("--");
      value.setForeground(TEXT_SOFT);
      value.setFont(value.getFont().deriveFont(Font.BOLD, uiFont(9f)));
      return value;
    }

    private static String formatBytes(long bytes) {
      if (bytes < 0L) return "--";
      double gibibytes = bytes / (1024.0 * 1024.0 * 1024.0);
      if (gibibytes >= 1.0) return String.format(Locale.ROOT, "%.1f GB", gibibytes);
      return String.format(Locale.ROOT, "%.0f MB", bytes / (1024.0 * 1024.0));
    }

    private static String formatUptime(long seconds) {
      long hours = seconds / 3600L;
      long minutes = (seconds % 3600L) / 60L;
      long remainder = seconds % 60L;
      return hours > 0L
          ? String.format(Locale.ROOT, "%dh %02dm", hours, minutes)
          : String.format(Locale.ROOT, "%dm %02ds", minutes, remainder);
    }

  }
}
