package com.jvn.hub;

import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import com.jvn.artwork.CommandIcon;
import com.jvn.hub.HubButtons.FlatButton;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.text.AbstractDocument;
import javax.swing.text.LabelView;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;

/** The Hub's About window. Build identity stays visible while inspecting the local configuration. */
final class HubAboutPanel extends JPanel {
  record Build(String version, String mode, String root, boolean developer, boolean safe, String gradleOptions) {}

  record Revision(String branch, String commit, int incoming) {
    static Revision read(EngineCheckout checkout) {
      String commit = checkout.readGitValue(List.of("git", "rev-parse", "--short", "HEAD"), "");
      String branch = checkout.readGitValue(List.of("git", "rev-parse", "--abbrev-ref", "HEAD"), "");
      return new Revision(branch, commit, checkout.readIncomingCommitCount());
    }

    String description() {
      if (branch.isBlank() || branch.equals("HEAD")) return commit;
      return commit.isBlank() ? branch : commit + "  ·  " + branch;
    }

    String updateStatus() {
      if (incoming < 0) return "Update status unavailable";
      if (incoming == 0) return "Up to date with " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF;
      return incoming + (incoming == 1 ? " new commit" : " new commits")
          + " on " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF;
    }
  }

  private final JLabel revision = label("", TEXT_SOFT, Font.PLAIN, 13);
  private final JLabel updates = label("Reading local revision…", TEXT_MUTED, Font.PLAIN, 12);
  private final FlatButton copy = action("Copy info", CommandIcon.Kind.COPY, 16);
  private final FlatButton close = action("Close", CommandIcon.Kind.CLOSE, 14);
  private final FlatButton toggle = action("Show details", CommandIcon.Kind.ARROW_DOWN, 14);
  private final JScrollPane details;
  private final Build build;
  private final String platform = property("os.name") + " " + property("os.version") + "  ·  " + property("os.arch");
  private final String javaRuntime = "Java " + property("java.version");

  private static FlatButton action(String title, CommandIcon.Kind kind, int size) {
    FlatButton button = new FlatButton(title, uiIcon(kind, size), BORDER_NEUTRAL);
    button.setForeground(TEXT_PRIMARY);
    return button;
  }

  static void showDialog(JFrame owner, Build build, EngineCheckout checkout) {
    JDialog dialog = new JDialog(owner, "About JVN Engine Hub", true);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setResizable(false);
    HubAboutPanel panel = new HubAboutPanel(build);
    dialog.setContentPane(panel);
    panel.close.addActionListener(e -> dialog.dispose());
    dialog.getRootPane().setDefaultButton(panel.close);
    dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    dialog.pack();
    dialog.setLocationRelativeTo(owner);

    // These Git commands only inspect local refs, but can still take seconds on a slow checkout.
    CompletableFuture.supplyAsync(() -> Revision.read(checkout))
        .exceptionally(error -> new Revision("", "", -1))
        .thenAcceptAsync(panel::setRevision, SwingUtilities::invokeLater);
    dialog.setVisible(true);
  }

  HubAboutPanel(Build build) {
    super(new BorderLayout());
    this.build = build;
    setBackground(BG);
    add(identity(), BorderLayout.NORTH);
    details = systemDetails();
    details.setVisible(false);
    add(details, BorderLayout.CENTER);

    copy.setEnabled(false);
    copy.addActionListener(e -> copyInfo());
    copy.setToolTipText("Copy version and system information without local paths or Gradle arguments");
    toggle.addActionListener(e -> toggleDetails());
    Box actions = Box.createHorizontalBox();
    actions.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_NEUTRAL), uiPadding(12, 16, 12, 16)));
    actions.add(toggle);
    actions.add(Box.createHorizontalGlue());
    actions.add(copy);
    actions.add(Box.createHorizontalStrut(ui(8)));
    actions.add(close);
    add(actions, BorderLayout.SOUTH);
  }

  private JPanel identity() {
    JPanel header = new GradientPanel(new BorderLayout(), BG_TOP, BG_BOTTOM);
    Box stack = Box.createVerticalBox();
    stack.setBorder(uiPadding(14, 18, 22, 18));
    JLabel logo = new JLabel(new JvnLogoIcon(ui(176), ui(90)));
    logo.setAlignmentX(Component.CENTER_ALIGNMENT);
    stack.add(logo);
    stack.add(Box.createVerticalStrut(ui(5)));
    stack.add(label("Java Vector Nexus", TEXT_PRIMARY, Font.BOLD, 23));
    stack.add(Box.createVerticalStrut(ui(4)));
    stack.add(label("Engine Hub  " + build.version(), ACCENT_MAINTENANCE, Font.BOLD, 15));
    stack.add(Box.createVerticalStrut(ui(18)));
    // Both lines are populated asynchronously. Reserve room for the text and status icon up front.
    for (JLabel line : List.of(revision, updates)) {
      line.setHorizontalAlignment(JLabel.CENTER);
      line.setPreferredSize(uiDimension(444, 18));
      line.setMaximumSize(line.getPreferredSize());
    }
    revision.setText(build.mode());
    stack.add(revision);
    stack.add(Box.createVerticalStrut(ui(7)));
    updates.setIconTextGap(ui(6));
    stack.add(updates);
    header.add(stack);
    return header;
  }

  void setRevision(Revision value) {
    String description = value.description();
    revision.setText(build.mode() + (description.isBlank() ? "" : "  ·  " + description));
    revision.setToolTipText(revision.getText());
    int count = value.incoming();
    updates.setText(value.updateStatus());
    updates.setIcon(uiIcon(count > 0 ? CommandIcon.Kind.UPDATE
        : count == 0 ? CommandIcon.Kind.CHECK : CommandIcon.Kind.ABOUT, 16));
    updates.setForeground(count > 0 ? ACCENT_SAFE : count == 0 ? ACCENT_GREEN : TEXT_SOFT);
    updates.setToolTipText("Based on the last local fetch of " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF);
    copy.setEnabled(true);
  }

  /** A support summary that leaves out local paths and custom Gradle arguments. */
  String summary() {
    return String.join("\n", "JVN Engine Hub " + build.version(), revision.getText(), updates.getText(),
        platform, javaRuntime, displayScaleDetails(), modes());
  }

  private void copyInfo() {
    try {
      Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary()), null);
      copy.setText("Copied");
      copy.setIcon(uiIcon(CommandIcon.Kind.CHECK, 16));
    } catch (IllegalStateException | SecurityException ex) {
      copy.setText("Retry copy");
      copy.setIcon(uiIcon(CommandIcon.Kind.WARNING, 16));
    }
  }

  private JScrollPane systemDetails() {
    JTextPane text = new JTextPane();
    // Let long paths wrap between characters without inserting breaks into the copied text.
    text.setEditorKit(new StyledEditorKit() {
      @Override public ViewFactory getViewFactory() {
        ViewFactory defaults = super.getViewFactory();
        return element -> {
          if (!AbstractDocument.ContentElementName.equals(element.getName())) return defaults.create(element);
          return new LabelView(element) {
            @Override public float getMinimumSpan(int axis) {
              return axis == View.X_AXIS ? 0 : super.getMinimumSpan(axis);
            }
          };
        };
      }
    });
    text.setBackground(BG);
    text.setForeground(TEXT_SOFT);
    text.setFont(revision.getFont().deriveFont(uiFont(12f)));
    text.setBorder(uiPadding(16, 22, 16, 22));
    text.setSelectionColor(SELECTION_BG);
    text.setSelectedTextColor(TEXT_PRIMARY);
    text.getAccessibleContext().setAccessibleName("System details");
    section(text, "Engine location", build.root());
    section(text, javaRuntime, property("java.home"));
    section(text, platform, displayScaleDetails());
    section(text, "Launch settings", modes() + (build.developer() ? "\nGradle: " + build.gradleOptions() : ""));
    SimpleAttributeSet spacing = new SimpleAttributeSet();
    StyleConstants.setLineSpacing(spacing, 0.18f);
    text.getStyledDocument().setParagraphAttributes(0, text.getDocument().getLength(), spacing, false);
    text.setEditable(false);
    text.setCaretPosition(0);
    JScrollPane scroll = new JScrollPane(text, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
        JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_NEUTRAL));
    scroll.setPreferredSize(uiDimension(480, 246));
    HubInputs.styleScrollBar(scroll.getVerticalScrollBar());
    return scroll;
  }

  private static void section(JTextPane text, String heading, String value) {
    if (text.getDocument().getLength() > 0) text.replaceSelection("\n\n");
    SimpleAttributeSet style = new SimpleAttributeSet();
    StyleConstants.setBold(style, true);
    StyleConstants.setForeground(style, TEXT_PRIMARY);
    text.setCharacterAttributes(style, true);
    text.replaceSelection(heading);
    StyleConstants.setBold(style, false);
    StyleConstants.setForeground(style, TEXT_SOFT);
    text.setCharacterAttributes(style, true);
    text.replaceSelection("\n" + value);
  }

  private static String property(String name) {
    return HubText.firstNonBlank(System.getProperty(name), "unknown");
  }

  private String modes() {
    return "Developer Mode " + (build.developer() ? "on" : "off")
        + "  ·  Safe Mode " + (build.safe() ? "on" : "off");
  }

  private static JLabel label(String title, Color color, int style, int size) {
    JLabel label = new JLabel(title);
    label.setForeground(color);
    label.setFont(label.getFont().deriveFont(style, uiFont(size)));
    label.setAlignmentX(Component.CENTER_ALIGNMENT);
    return label;
  }

  @Override public Dimension getPreferredSize() {
    // The width stays put when the branch name arrives or the details are opened.
    return new Dimension(ui(480), super.getPreferredSize().height);
  }

  private void toggleDetails() {
    boolean open = !details.isVisible();
    details.setVisible(open);
    toggle.setText(open ? "Hide details" : "Show details");
    toggle.setIcon(uiIcon(open ? CommandIcon.Kind.ARROW_UP : CommandIcon.Kind.ARROW_DOWN, 14));
    Window dialog = SwingUtilities.getWindowAncestor(this);
    if (dialog == null) return;
    // Leave the heading in place where possible. Only the details scroll on short screens.
    var config = dialog.getGraphicsConfiguration();
    Rectangle bounds = config.getBounds();
    Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(config);
    int bottom = bounds.y + bounds.height - insets.bottom;
    int height = Math.min(dialog.getPreferredSize().height, bottom - bounds.y - insets.top);
    dialog.setBounds(dialog.getX(), Math.min(dialog.getY(), bottom - height), dialog.getWidth(), height);
  }
}
