package com.jvn.swing;

import com.jvn.core.engine.Engine;
import com.jvn.core.scene2d.Scene2D;
import com.jvn.core.scene2d.Scene2DBase;
import com.jvn.core.graphics.Camera2D;
import com.jvn.core.graphics.ViewportScaler2D;
import com.jvn.core.input.InputCode;
import com.jvn.core.scene.Scene;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shows a running game in a Swing window, as an alternative to the JavaFX one.
 *
 * <p>{@code JvnApp} uses it when the user chooses the Swing interface. It draws 2D scenes, scaled to fit the
 * window; for other scenes, it only shows a message. Keyboard and mouse are passed to the engine's input.
 */
public class SwingLauncher {
  /**
   * Opens the game window and returns at once. The engine is updated about 60 times a second, and closing the
   * window ends the program.
   *
   * @param engine the engine to run; {@code null} shows an empty window
   */
  public static void launch(Engine engine) {
    JFrame frame = new JFrame(engine != null && engine.getConfig() != null ? engine.getConfig().title() : "JVN");
    int w = engine != null && engine.getConfig() != null ? engine.getConfig().width() : 960;
    int h = engine != null && engine.getConfig() != null ? engine.getConfig().height() : 540;
    SwingSceneRendererRegistry rendererRegistry = createRendererRegistry(engine);

    SwingBlitter2D.Images images = new SwingBlitter2D.Images();
    JPanel panel = new JPanel() {
      @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, getWidth(), getHeight());
        if (engine != null) {
          Scene current = engine.scenes().peek();
          SwingBlitter2D bl = new SwingBlitter2D(g2, images);
          boolean rendered = rendererRegistry.render(current,
              new SwingSceneRendererRegistry.RenderContext(g2, bl, getWidth(), getHeight()));
          if (!rendered) {
            g2.setColor(Color.WHITE);
            g2.drawString("JVN Swing - No compatible scene loaded", 20, 30);
          }
          bl.dispose();
        }
        g2.dispose();
      }
    };
    panel.setFocusable(true);
    panel.requestFocusInWindow();

    // Input wiring
    panel.addKeyListener(new KeyAdapter() {
      @Override public void keyPressed(KeyEvent e) {
        if (engine != null && engine.input() != null) engine.input().keyDown(inputCode(e.getKeyCode()));
      }
      @Override public void keyReleased(KeyEvent e) {
        if (engine != null && engine.input() != null) engine.input().keyUp(inputCode(e.getKeyCode()));
      }
    });
    panel.addMouseMotionListener(new MouseMotionAdapter() {
      @Override public void mouseMoved(MouseEvent e) {
        moveMouse(engine, panel.getWidth(), panel.getHeight(), e.getX(), e.getY());
      }
      @Override public void mouseDragged(MouseEvent e) {
        moveMouse(engine, panel.getWidth(), panel.getHeight(), e.getX(), e.getY());
      }
    });
    panel.addMouseListener(new MouseAdapter() {
      @Override public void mousePressed(MouseEvent e) {
        if (engine != null && engine.input() != null) engine.input().mouseDown(mapButton(e.getButton()));
      }
      @Override public void mouseReleased(MouseEvent e) {
        if (engine != null && engine.input() != null) engine.input().mouseUp(mapButton(e.getButton()));
      }
    });
    panel.addMouseWheelListener(e -> {
      if (engine != null && engine.input() != null) engine.input().addScrollDeltaY(-e.getPreciseWheelRotation());
    });

    JPanel root = new JPanel(new BorderLayout());
    // Swing's engine information dialog contains only the optional credit.
    if (engine == null || engine.getConfig() == null || engine.getConfig().settingsCredit()) {
      JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
      toolbar.setBackground(Color.decode("#202020"));
      JButton settings = new JButton("Settings");
      settings.setName("jvn-runtime-settings");
      settings.addActionListener(event -> showEngineSettings(frame));
      toolbar.add(settings);
      root.add(toolbar, BorderLayout.NORTH);
    }
    root.add(panel, BorderLayout.CENTER);
    frame.setContentPane(root);
    frame.setSize(w, h);
    frame.setLocationRelativeTo(null);
    applyLinuxDefaultWindowState(frame);
    frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    frame.addWindowListener(new WindowAdapter() {
      @Override public void windowClosing(WindowEvent event) {
        if (engine != null) engine.stop();
      }
    });
    frame.setVisible(true);

    FrameClock clock = new FrameClock();
    Timer timer = new Timer(16, evt -> {
      long deltaMs = clock.tick(System.nanoTime());
      if (engine != null) engine.update(deltaMs);
      panel.repaint();
    });
    timer.start();
  }

  /**
   * Returns the input code of a key, with the name that JavaFX gives it. {@link KeyEvent#getKeyText} can't be
   * used, because it returns names in the language of the computer, which match no key binding.
   *
   * @param awtKey one of the {@code VK_} constants of {@link KeyEvent}
   */
  static InputCode inputCode(int awtKey) {
    String name = KEY_NAMES.get(awtKey);
    return InputCode.key(name == null ? "KEY_" + awtKey : name);
  }

  /** Name of each AWT key as JavaFX calls it, by its {@code VK_} number. */
  private static final Map<Integer, String> KEY_NAMES = keyNames();

  /**
   * Collects the names from the constants of {@link KeyEvent} and changes those that JavaFX names differently.
   * If two constants have the same number, the one found first is used.
   */
  private static Map<Integer, String> keyNames() {
    Map<Integer, String> names = new HashMap<>();
    for (Field field : KeyEvent.class.getFields()) {
      if (!field.getName().startsWith("VK_")) continue;
      String name = field.getName().substring("VK_".length());
      if (name.startsWith("KP_")) name = name.substring("KP_".length()); // Arrows on the number pad.
      else if (name.matches("NUMPAD\\d")) name = "NUMPAD_" + name.charAt(name.length() - 1);
      else if (name.equals("PRINTSCREEN")) name = "PRINT_SCREEN";
      try {
        names.putIfAbsent(field.getInt(null), name);
      } catch (IllegalAccessException impossible) {
        throw new IllegalStateException(impossible);
      }
    }
    return Map.copyOf(names);
  }

  /**
   * Measures the time between frames in whole milliseconds. What is left over counts towards the next frame, so
   * that the game doesn't fall behind the clock.
   */
  static final class FrameClock {
    private long measuredUntil;
    private boolean running;

    /**
     * Returns the milliseconds since the last call; 0 for the first one.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     */
    long tick(long nowNanos) {
      if (!running) {
        running = true;
        measuredUntil = nowNanos;
      }
      long elapsedMs = (nowNanos - measuredUntil) / 1_000_000L;
      measuredUntil += elapsedMs * 1_000_000L;
      return elapsedMs;
    }
  }

  /**
   * Creates the window with the engine's logo and version. It isn't shown yet.
   *
   * @param owner game window that it blocks and is centered on
   */
  static JDialog createEngineSettings(JFrame owner) {
    JDialog dialog = new JDialog(owner, "Settings", true);
    JPanel content = new JPanel(new BorderLayout(12, 12));
    content.setBackground(Color.decode("#202020"));
    content.setBorder(BorderFactory.createEmptyBorder(22, 22, 22, 22));
    JLabel title = new JLabel("Engine information"); title.setForeground(Color.WHITE);
    JPanel credit = new JPanel(new FlowLayout(FlowLayout.CENTER, 9, 8));
    credit.setName("jvn-settings-credit"); credit.setOpaque(false);
    JLabel prefix = new JLabel("Made with"); prefix.setForeground(Color.WHITE);
    var mark = com.jvn.branding.EngineBranding.settingsLogo();
    double scale = Math.min(100.0 / mark.getWidth(), 50.0 / mark.getHeight());
    JLabel logo = new JLabel(new ImageIcon(mark.getScaledInstance(
        Math.max(1, (int) Math.round(scale * mark.getWidth())),
        Math.max(1, (int) Math.round(scale * mark.getHeight())), Image.SCALE_SMOOTH)));
    logo.getAccessibleContext().setAccessibleName("JVN");
    JLabel version = new JLabel("(" + com.jvn.branding.EngineBranding.version() + ")"); version.setForeground(Color.WHITE);
    credit.add(prefix); credit.add(logo); credit.add(version);
    credit.getAccessibleContext().setAccessibleName(com.jvn.branding.EngineBranding.accessibleCredit());
    JButton close = new JButton("Close"); close.addActionListener(event -> dialog.dispose());
    content.add(title, BorderLayout.NORTH); content.add(credit, BorderLayout.CENTER); content.add(close, BorderLayout.SOUTH);
    dialog.setContentPane(content); dialog.pack(); dialog.setMinimumSize(new Dimension(360, 210));
    dialog.setSize(400, 240); dialog.setLocationRelativeTo(owner);
    return dialog;
  }

  /** Shows the engine information and waits until it is closed. */
  private static void showEngineSettings(JFrame owner) { createEngineSettings(owner).setVisible(true); }

  /** Turns a position in the window into one in the scene, which is drawn scaled to fit the window. */
  static void moveMouse(Engine engine, int panelWidth, int panelHeight, double x, double y) {
    if (engine == null || engine.input() == null) return;
    var vp = viewport(engine, panelWidth, panelHeight);
    engine.input().setMousePosition(vp.screenToLogicalX(x), vp.screenToLogicalY(y));
  }

  /**
   * Returns how the scene is scaled and moved to fit into the window. Without a configuration, the scene is as
   * large as the window.
   */
  private static ViewportScaler2D.Transform viewport(Engine engine, double w, double h) {
    var config = engine == null ? null : engine.getConfig();
    return ViewportScaler2D.fit(config == null ? w : config.width(), config == null ? h : config.height(), w, h);
  }

  /**
   * Returns the engine's number of a mouse button: 1 for left, 2 for middle and 3 for right. Other buttons
   * count as left.
   */
  private static int mapButton(int awtButton) {
    return switch (awtButton) {
      case MouseEvent.BUTTON1 -> 1;
      case MouseEvent.BUTTON2 -> 2;
      case MouseEvent.BUTTON3 -> 3;
      default -> 1;
    };
  }

  /**
   * Creates the renderers for the window. Only {@link Scene2D} has one: it fills the window with black and
   * draws the scene scaled into it. A {@link Scene2DBase} without a camera gets one.
   */
  private static SwingSceneRendererRegistry createRendererRegistry(Engine engine) {
    SwingSceneRendererRegistry reg = new SwingSceneRendererRegistry();
    reg.register(Scene2D.class, (scene2D, ctx) -> {
      double w = ctx.width();
      double h = ctx.height();
      SwingBlitter2D bl = ctx.blitter();
      bl.clear(0, 0, 0, 1);
      if (scene2D instanceof Scene2DBase s2db) {
        if (engine != null) s2db.setInput(engine.input());
        if (s2db.getCamera() == null) s2db.setCamera(new Camera2D());
      }
      var vp = viewport(engine, w, h);
      bl.push();
      bl.translate(vp.offsetX(), vp.offsetY());
      bl.scale(vp.scale(), vp.scale());
      scene2D.render(bl, vp.targetWidth(), vp.targetHeight());
      bl.pop();
    });
    return reg;
  }

  /** Maximizes the window on Linux and does nothing on other systems. */
  private static void applyLinuxDefaultWindowState(JFrame frame) {
    if (frame == null || !isLinux()) return;
    frame.setExtendedState(frame.getExtendedState() | Frame.MAXIMIZED_BOTH);
  }

  /** Returns whether this computer runs Linux. */
  private static boolean isLinux() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
  }
}
