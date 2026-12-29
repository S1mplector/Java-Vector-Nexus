package com.jvn.hub;

import com.jvn.artwork.CommandIcon.Kind;
import com.jvn.performance.PerformanceChart;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import static com.jvn.hub.HubButtons.*;
import static com.jvn.hub.HubInputs.*;
import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;
import static com.jvn.hub.RenderPipelineSettings.*;

/** Draft launch preferences and measurements from the last managed process. */
final class RenderDashboard extends JPanel {
  interface Actions {
    boolean save(Mode mode, Options options);
    void run(String action);
    boolean busy();
  }

  private final RenderSession session;
  private final Actions actions;
  private final CardLayout layout = new CardLayout();
  private final JPanel pages = new JPanel(layout);
  private final JLabel status = label("", 12), source = label("", 12), details = label("", 12);
  private final JLabel measured = label("", 18), metrics = label("", 13), gpu = label("", 12);
  private final JLabel pending = label("", 12), next = label("", 13);
  private final JTextArea history = new JTextArea(), diagnostics = new JTextArea();
  private final JToggleButton[] modes = toggles("Adaptive", "GPU preferred", "Software");
  private final JToggleButton[] presets = toggles("Efficient", "Balanced", "Performance", "Custom");
  private final JToggleButton vsync = toggle("VSync"), dirty = toggle("Dirty regions"), cull = toggle("Occlusion culling");
  private final JToggleButton verbose = toggle("Verbose output"), regions = toggle("Show dirty regions");
  private final JToggleButton overdraw = toggle("Show overdraw"), graph = toggle("Capture render graph");
  private final JToggleButton glx = toggle("Linux GLX recovery");
  private final JSpinner fps = new JSpinner(new SpinnerNumberModel(0, 0, 240, 1));
  private final JComboBox<String> cache = new JComboBox<>(new String[]{"Complex shapes", "All shapes", "Off"});
  private final List<JButton> launchers = new ArrayList<>();
  private final Plot plot = new Plot();
  private final Timer timer = new Timer(500, e -> update());
  private Mode savedMode;
  private Options saved;
  private JButton apply, stop;
  private boolean loading, sampling;
  private int tick;

  RenderDashboard(RenderSession session, Mode mode, Options options, Actions actions) {
    super(new BorderLayout(0, ui(12)));
    this.session = session;
    this.actions = actions;
    setBackground(PANEL_BG);
    setBorder(uiPadding(14,16,14,16));
    var header = new GradientPanel(new BorderLayout(ui(12),0), PANEL_BG_TOP, PANEL_BG);
    header.setBorder(uiPadding(12,14,12,14));
    header.add(new JLabel(uiIcon(Kind.DIAGNOSTICS, 44)), BorderLayout.WEST);
    measured.setFont(measured.getFont().deriveFont(Font.BOLD));
    header.add(grid(2, measured, source));
    header.add(launch("Check renderer", Kind.REFRESH, "probe"), BorderLayout.EAST);
    var nav = toggles("Overview", "Performance", "Diagnostics", "Advanced");
    for (var tab : nav) tab.addActionListener(e -> layout.show(pages, tab.getText()));
    nav[0].setSelected(true);
    var top = pane();
    top.add(header);
    top.add(grid(1, nav), BorderLayout.SOUTH);
    add(top, BorderLayout.NORTH);

    pages.setOpaque(false);
    pages.add(overview(), "Overview");
    pages.add(performance(), "Performance");
    pages.add(diagnostics(), "Diagnostics");
    pages.add(advanced(), "Advanced");
    add(pages);

    var footer = pane();
    footer.add(pending, BorderLayout.NORTH);
    apply = button("Apply", Kind.SAVE, () -> save());
    stop = button("Stop", Kind.STOP, () -> actions.run("stop"));
    footer.add(grid(1, button("Restore defaults", Kind.REFRESH, () -> load(Mode.AUTO, Options.defaults())),
        stop, apply, launch("Run Editor", Kind.EDITOR, "editor")));
    add(footer, BorderLayout.SOUTH);

    for (int i = 0; i < 3; i++) {
      int budget = 30 << i;
      presets[i].addActionListener(e -> {
        fps.setValue(budget);
        cache.setSelectedIndex(budget == 120 ? 1 : 0);
        vsync.setSelected(true);
        dirty.setSelected(true);
        cull.setSelected(true);
      });
    }
    for (var control : List.of(vsync, dirty, cull)) control.addActionListener(e -> presets[3].setSelected(true));
    fps.addChangeListener(e -> { if (!loading) presets[3].setSelected(true); });
    cache.addActionListener(e -> { if (!loading) presets[3].setSelected(true); });
    graph.addActionListener(e -> { if (graph.isSelected()) dirty.setSelected(true); dirty.setEnabled(!graph.isSelected()); });
    sync(mode, options);
    update();
  }

  private JPanel overview() {
    styleHubSpinner(fps, uiDimension(94,32));
    fps.setToolTipText("0 uses automatic pacing. Manual limits range from 15 to 240 FPS.");
    return grid(8, title("Renderer preference"), grid(1, modes), next,
        title("Preview preset"), grid(1, presets),
        grid(2, label("Efficient 30 FPS    /    Balanced 60 FPS    /    Performance 120 FPS", 12),
            label("All presets enable VSync, dirty regions and culling. Performance caches all shapes.", 12)),
        grid(1, label("Preview FPS   ·   0 = auto", 12), fps, vsync), status);
  }

  private JPanel performance() {
    var panel = pane();
    var head = pane();
    var range = new JComboBox<>(PerformanceChart.Range.values());
    styleHubComboBox(range, uiDimension(90, 30));
    range.setSelectedItem(session.load.range());
    range.addActionListener(e -> {
      session.load.setRange((PerformanceChart.Range) range.getSelectedItem());
      session.times.setRange(session.load.range());
      plot.repaint();
    });
    var timing = toggle("Frame time");
    timing.addActionListener(e -> { plot.timing = timing.isSelected(); plot.repaint(); });
    head.add(metrics);
    head.add(grid(1, timing, range, launch("Run benchmark", Kind.PLAY, "benchmark")), BorderLayout.SOUTH);
    panel.add(head, BorderLayout.NORTH);
    panel.add(plot);
    var bottom = pane();
    bottom.add(gpu, BorderLayout.NORTH);
    bottom.add(scroll(history, 116));
    panel.add(bottom, BorderLayout.SOUTH);
    return panel;
  }

  private JPanel diagnostics() {
    var box = pane();
    box.add(scroll(diagnostics, 110));
    box.add(grid(5, title("Next session only"), grid(1, verbose, graph), grid(1, regions, overdraw),
        label("Graph capture requires dirty regions. A renderer check leaves these switches armed.", 12),
        grid(1, button("Copy report", Kind.COPY, () -> actions.run("copy")),
            button("Render graph", Kind.DIAGNOSTICS, () -> actions.run("graph")),
            launch("Profile Editor", Kind.TESTS, "profile"))), BorderLayout.SOUTH);
    return box;
  }

  private JPanel advanced() {
    styleHubComboBox(cache, uiDimension(220,32));
    boolean linux = System.getProperty("os.name","").startsWith("Linux");
    return grid(7, title("Scene updates"), grid(1, dirty, cull),
        label("Redraw changed regions and skip obscured content to reduce rendering work.", 12),
        grid(1, label("Shape cache", 13), cache), details,
        linux ? glx : label("GLX recovery is available on Linux.", 12),
        launch("Inspect render stack", Kind.ABOUT, "stack"));
  }

  private void load(Mode mode, Options options) {
    loading = true;
    modes[mode.ordinal()].setSelected(true);
    vsync.setSelected(options.vsync());
    fps.setValue(options.previewMaxFps());
    dirty.setSelected(options.dirtyRegions());
    cull.setSelected(options.occlusionCulling());
    cache.setSelectedIndex(options.shapeCache().ordinal());
    verbose.setSelected(options.verbose());
    graph.setSelected(options.printRenderGraph());
    dirty.setEnabled(!graph.isSelected());
    regions.setSelected(options.showDirtyRegions());
    overdraw.setSelected(options.showOverdraw());
    glx.setSelected(options.linuxGlxRecovery());
    int index = switch (options.previewMaxFps()) { case 30 -> 0; case 60 -> 1; case 120 -> 2; default -> 3; };
    if (!options.vsync() || !options.dirtyRegions() || !options.occlusionCulling()
        || cache.getSelectedIndex() != (index == 2 ? 1 : 0)) index = 3;
    presets[index].setSelected(true);
    loading = false;
  }

  private Options draft() {
    return new Options(vsync.isSelected(), dirty.isSelected(), cull.isSelected(),
        ShapeCache.values()[cache.getSelectedIndex()], verbose.isSelected(), regions.isSelected(),
        overdraw.isSelected(), graph.isSelected(), glx.isSelected(), (Integer) fps.getValue());
  }

  private Mode mode() {
    for (Mode mode : Mode.values()) if (modes[mode.ordinal()].isSelected()) return mode;
    return Mode.AUTO;
  }

  void sync(Mode mode, Options options) {
    if (saved == null || (savedMode == mode() && saved.equals(draft()))) load(mode, options);
    savedMode = mode;
    saved = options;
  }

  private boolean save() {
    try { fps.commitEdit(); }
    catch (java.text.ParseException error) { fps.requestFocusInWindow(); return false; }
    var options = draft();
    if (!actions.save(mode(), options)) return false;
    savedMode = mode();
    saved = options;
    load(savedMode, saved);
    update();
    return true;
  }

  private void update() {
    boolean busy = actions.busy();
    boolean changes = savedMode != mode() || !saved.equals(draft());
    for (var b : launchers) b.setEnabled(!busy);
    stop.setEnabled(session.running);
    apply.setEnabled(changes);
    measured.setText(session.renderer());
    measured.setForeground(session.fallback() ? ACCENT_SAFE : TEXT_PRIMARY);
    source.setText(session.label + "   ·   " + session.activity + "   ·   " + System.getProperty("os.name")
        + " " + System.getProperty("os.arch"));
    next.setText(mode().backendOrder(System.getProperty("os.name","")));
    details.setText("Shape caching trades graphics memory for less repeated geometry work.");
    status.setText(session.fallback() ? "JavaFX fell back to software. Check the graphics driver or try Adaptive."
        : !session.started ? "Check renderer to verify which pipeline JavaFX initializes." : "Measured with   ·   " + session.settings());
    status.setForeground(session.fallback() ? ACCENT_SAFE : TEXT_SOFT);
    pending.setForeground(changes ? ACCENT_SAFE : TEXT_SOFT);
    pending.setText((changes ? "Unsaved   ·   Launch actions apply these settings first" : "Next launch   ·   " + savedMode.displayName())
        + "   ·   " + previewBudgetSummary(draft()));
    metrics.setText(session.metrics.isEmpty() ? "Start a benchmark or launch the Editor to record frame intervals." : session.metrics);
    gpu.setText((session.gpu.isEmpty() ? "GPU counters unavailable" : session.gpu)
        + (plot.timing ? "    /    Worst frame per sample in ms" : "    /    Green FPS relative to target    Blue heap    Orange CPU"));
    String runs = session.runs.isEmpty() ? "15 seconds   ·   4K backgrounds, expressions, camera movement, lighting, particles and dialogue.\n"
        + "The last five completed runs appear here. Spikes exceed 1.5 frame intervals." : String.join("\n\n", session.runs);
    if (!history.getText().equals(runs)) { history.setText(runs); history.setCaretPosition(0); }
    String report = session.report();
    if (!diagnostics.getText().equals(report)) { diagnostics.setText(report); diagnostics.setCaretPosition(0); }
    plot.repaint();
    if (isShowing() && plot.isShowing() && tick++ % 5 == 0 && !sampling) {
      sampling = true;
      new SwingWorker<String,Void>() {
        protected String doInBackground() { return GpuReading.sample(); }
        protected void done() {
          try { session.gpu = get(); } catch (Exception ignored) { session.gpu = ""; }
          sampling = false;
        }
      }.execute();
    }
  }

  @Override public void addNotify() { super.addNotify(); timer.start(); }
  @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

  private JButton launch(String text, Kind icon, String action) {
    var b = button(text, icon, () -> {
      if (actions.busy()) return;
      if (action.equals("stack") || save()) actions.run(action);
      update();
    });
    launchers.add(b);
    return b;
  }

  private static JPanel pane() {
    var p = new JPanel(new BorderLayout(ui(8),ui(8)));
    p.setOpaque(false);
    return p;
  }

  private static JPanel grid(int rows, Component... parts) {
    var p = pane();
    p.setLayout(new GridLayout(rows, 0, ui(8), ui(6)));
    for (var part : parts) p.add(part);
    return p;
  }

  private static JLabel label(String text, int size) {
    var l = new JLabel(text);
    l.setFont(l.getFont().deriveFont(Font.PLAIN,uiFont(size)));
    l.setForeground(TEXT_SOFT);
    return l;
  }

  private static JLabel title(String text) {
    var l = label(text, 15);
    l.setFont(l.getFont().deriveFont(Font.BOLD));
    l.setForeground(TEXT_PRIMARY);
    return l;
  }

  private static JScrollPane scroll(JTextArea area, int height) {
    area.setEditable(false);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    area.setBackground(PANEL_BG);
    area.setForeground(TEXT_PRIMARY);
    area.setBorder(uiPadding(7,9,7,9));
    area.setFont(area.getFont().deriveFont(Font.PLAIN, uiFont(12)));
    var scroll = new JScrollPane(area);
    scroll.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
    scroll.setPreferredSize(uiDimension(500,height));
    return scroll;
  }

  private static JButton button(String text, Kind kind, Runnable action) {
    var b = new FlatButton(text, uiIcon(kind,18), null);
    b.setBorder(uiPadding(7,10,7,10));
    b.addActionListener(e -> action.run());
    return b;
  }

  private static JToggleButton toggle(String name) {
    var b = flatToggle(name, false, ACCENT_RENDER);
    b.setBorder(uiPadding(6,8,6,8));
    return b;
  }

  private static JToggleButton[] toggles(String... names) {
    var group = new ButtonGroup();
    var buttons = new JToggleButton[names.length];
    for (int i = 0; i < names.length; i++) group.add(buttons[i] = toggle(names[i]));
    return buttons;
  }

  private final class Plot extends JComponent {
    boolean timing;
    double x = -1;
    Plot() {
      setPreferredSize(uiDimension(500,160));
      setToolTipText("");
      addMouseMotionListener(new MouseMotionAdapter() {
        @Override public void mouseMoved(MouseEvent e) { x = contains(e.getPoint()) ? e.getX() : -1; repaint(); }
        @Override public void mouseDragged(MouseEvent e) { mouseMoved(e); }
      });
      addMouseListener(new java.awt.event.MouseAdapter() {
        @Override public void mouseExited(MouseEvent e) { x = -1; repaint(); }
      });
    }
    PerformanceChart chart() { return timing ? session.times : session.load; }
    @Override public String getToolTipText(MouseEvent e) { return chart().tooltip(getWidth(), e.getX(), true); }
    @Override protected void paintComponent(Graphics g) { chart().paint((Graphics2D) g,getWidth(),getHeight(),x); }
  }
}
