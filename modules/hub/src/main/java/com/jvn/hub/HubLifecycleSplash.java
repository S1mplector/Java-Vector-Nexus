package com.jvn.hub;

import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;
import javax.swing.SwingConstants;

/**
 * The borderless window shown in the middle of the screen while the Hub starts and closes.
 *
 * <p>There are two kinds, each with its own factory method:
 * <ul>
 * <li>{@link #startup()} shows the logo and version. It has no other controls. Close it with
 * {@link #closeAfter}.
 * <li>{@link #shutdown(String)} also shows what is being closed and a moving progress bar.
 * {@link #completeShutdown} replaces them with a closing message and then closes the window.
 * </ul>
 *
 * <p>{@link #completeShutdown} fails with a {@link NullPointerException} on the startup window, whose controls
 * are {@code null}. The window stays on top of all others and never closes by itself. For use on the Swing
 * thread.
 */
final class HubLifecycleSplash extends JWindow {
  private final JLabel status;
  private final JLabel thanks;
  private final JProgressBar progress;

  /** Creates the window. The three controls are null for the startup window, which has none. */
  private HubLifecycleSplash(JPanel content, int width, int height,
                             JLabel status, JLabel thanks, JProgressBar progress) {
    this.status = status;
    this.thanks = thanks;
    this.progress = progress;
    HubApplicationIcon.applyTo(this);
    setBackground(new Color(0, 0, 0, 0));
    setContentPane(content);
    setAlwaysOnTop(true);
    setSize(ui(width), ui(height));
  }

  /** Creates the window shown while the Hub starts, without showing it. */
  static HubLifecycleSplash startup() {
    JPanel pane = new JPanel();
    pane.setOpaque(false);
    pane.setLayout(new BoxLayout(pane, BoxLayout.Y_AXIS));
    pane.setBorder(uiPadding(18, 18, 18, 18));

    JLabel logo = centered(new JLabel(new JvnLogoIcon(ui(230), ui(118))));
    JLabel version = centered(new JLabel(HubVersion.displayVersionLabel(HubVersion.VERSION)));
    version.setForeground(Color.decode("#f4f6f8"));
    version.setFont(version.getFont().deriveFont(Font.BOLD, uiFont(18f)));
    JLabel source = centered(new JLabel(HubVersion.isRunningFromSource() ? "Running from source" : ""));
    source.setForeground(Color.decode("#d5dae0"));
    source.setFont(source.getFont().deriveFont(Font.BOLD, uiFont(12f)));
    source.setVisible(!source.getText().isBlank());

    pane.add(Box.createVerticalGlue());
    pane.add(logo);
    pane.add(version);
    pane.add(Box.createVerticalStrut(ui(4)));
    pane.add(source);
    pane.add(Box.createVerticalGlue());
    return new HubLifecycleSplash(pane, 520, 300, null, null, null);
  }

  /** Creates the window shown while the Hub closes, without showing it. {@code detail} says what is being closed. */
  static HubLifecycleSplash shutdown(String detail) {
    JPanel pane = new JPanel(new GridBagLayout());
    pane.setOpaque(false);
    pane.setBorder(uiPadding(24, 34, 24, 34));
    JPanel stack = new JPanel();
    stack.setOpaque(false);
    stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

    JLabel logo = centered(new JLabel(new JvnLogoIcon(ui(150), ui(76))));
    JLabel title = centered(new JLabel("Closing JVN"));
    title.setForeground(Color.decode("#f4f4f4"));
    title.setFont(title.getFont().deriveFont(Font.BOLD, uiFont(20f)));
    JLabel status = centered(new JLabel(detail));
    status.setForeground(Color.decode("#b8b8b8"));
    status.setFont(status.getFont().deriveFont(Font.BOLD, uiFont(12f)));
    JProgressBar progress = new JProgressBar();
    progress.setAlignmentX(Component.CENTER_ALIGNMENT);
    progress.setIndeterminate(true);
    progress.setBorderPainted(false);
    progress.setBackground(Color.decode("#111111"));
    progress.setForeground(ACCENT_DEV);
    progress.setMaximumSize(new Dimension(ui(300), ui(5)));
    progress.setPreferredSize(new Dimension(ui(300), ui(5)));
    JLabel thanks = centered(new JLabel("Thank you for choosing JVN."));
    thanks.setForeground(Color.decode("#ff9933"));
    thanks.setFont(thanks.getFont().deriveFont(Font.BOLD, uiFont(14f)));
    thanks.setVisible(false);

    stack.add(logo);
    stack.add(Box.createVerticalStrut(ui(9)));
    stack.add(title);
    stack.add(Box.createVerticalStrut(ui(9)));
    stack.add(status);
    stack.add(Box.createVerticalStrut(ui(9)));
    stack.add(progress);
    stack.add(Box.createVerticalStrut(ui(9)));
    stack.add(thanks);
    pane.add(stack);
    return new HubLifecycleSplash(pane, 390, 245, status, thanks, progress);
  }

  /** Centers a label in its column and returns it. */
  private static JLabel centered(JLabel label) {
    label.setAlignmentX(Component.CENTER_ALIGNMENT);
    label.setHorizontalAlignment(SwingConstants.CENTER);
    return label;
  }

  /** Shows the window in the middle of the screen. */
  void showCentered() {
    setLocationRelativeTo(null);
    setVisible(true);
    toFront();
  }

  /**
   * Shows that everything is closed, waits for 850 milliseconds, closes the window and runs {@code afterClose}.
   * Only for the window from {@link #shutdown}; the startup window has none of the controls that this changes.
   *
   * @param afterClose what to do after the window is gone, or {@code null}
   */
  void completeShutdown(Runnable afterClose) {
    status.setText("Everything is safely closed.");
    progress.setIndeterminate(false);
    progress.setValue(100);
    thanks.setVisible(true);
    revalidate();
    repaint();
    closeAfter(850, afterClose);
  }

  /** Closes the window after a delay and then runs {@code afterClose}, which can be null. */
  void closeAfter(int visibleMillis, Runnable afterClose) {
    javax.swing.Timer closeDelay = new javax.swing.Timer(visibleMillis, event -> {
      ((javax.swing.Timer) event.getSource()).stop();
      dispose();
      if (afterClose != null) afterClose.run();
    });
    closeDelay.setRepeats(false);
    closeDelay.start();
  }
}
