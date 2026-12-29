package com.jvn.hub;

import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTextField;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.ToolTipManager;

import com.jvn.artwork.CommandIcon;

/**
 * The Hub's menus and menu items, and the help icon and tooltips that they share with fields.
 *
 * <p>Create menus and items here instead of with Swing's classes. They then have the colors of
 * {@link HubTheme}, and an item with a tooltip gets a help icon that shows that it has one.
 * {@link #configureToolTipManager} switches tooltips and help icons for the whole program at once.
 *
 * <p>What an item does is given by the caller. For use on the Swing thread.
 */
final class HubMenus {
  private HubMenus() {}

  /** Turns tooltips on or off in the whole Hub. This also hides the help icons. */
  static void configureToolTipManager(boolean enabled) {
    ToolTipManager.sharedInstance().setEnabled(enabled);
  }

  /** Creates a menu without a keyboard letter. */
  static JMenu hubMenu(String text, Color accent) {
    return hubMenu(text, accent, 0);
  }

  /** Creates a menu. {@code mnemonic} is a key code, or 0 for none. A null accent means the text color. */
  static JMenu hubMenu(String text, Color accent, int mnemonic) {
    Color tone = accent == null ? TEXT_PRIMARY : accent;
    JMenu menu = new HelpMenu(text);
    menu.setOpaque(true);
    menu.setBackground(BG_TOP);
    menu.setForeground(tone);
    menu.setFont(menu.getFont().deriveFont(Font.PLAIN, uiFont(12f)));
    if (mnemonic > 0) menu.setMnemonic(mnemonic);
    menu.getPopupMenu().setOpaque(true);
    menu.getPopupMenu().setBackground(PANEL_BG);
    menu.getPopupMenu().setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(ui(2), ui(1), ui(1), ui(1), tone.darker()),
        uiPadding(4, 3, 4, 3)));
    menu.putClientProperty("jvn.menu.accent", tone);
    return menu;
  }

  /** Creates a menu item that runs {@code action}. A tooltip adds a help icon. Tooltip, icon and accent can be null. */
  static JMenuItem hubMenuItem(
      String text,
      String tooltip,
      CommandIcon.Kind iconKind,
      Color accent,
      Runnable action) {
    JMenuItem item = new HelpMenuItem(text);
    styleMenuItem(item, accent);
    if (tooltip != null && !tooltip.isBlank()) item.setToolTipText(tooltip);
    if (iconKind != null) item.setIcon(uiIcon(iconKind, 15));
    item.addActionListener(e -> action.run());
    return item;
  }

  /** Creates a menu item with a check mark. Tooltip and accent can be null. */
  static JCheckBoxMenuItem hubCheckMenuItem(
      String text,
      String tooltip,
      Color accent,
      boolean selected) {
    JCheckBoxMenuItem item = new HelpCheckBoxMenuItem(text, selected);
    styleMenuItem(item, accent);
    if (tooltip != null && !tooltip.isBlank()) item.setToolTipText(tooltip);
    return item;
  }

  /** Applies the Hub's look. A null accent means the soft text color. */
  static void styleMenuItem(JMenuItem item, Color accent) {
    item.setOpaque(true);
    item.setBackground(PANEL_BG);
    item.setForeground(TEXT_PRIMARY);
    item.setFont(item.getFont().deriveFont(Font.PLAIN, uiFont(12f)));
    item.setBorder(uiPadding(5, 8, 5, 10));
    item.setBorderPainted(false);
    item.putClientProperty("jvn.menu.accent", accent == null ? TEXT_SOFT : accent);
  }

  /** Creates a card with a title and a detail, for the top of a menu. */
  static JComponent menuStatusCard(String titleText, String detailText, Color accent) {
    Color tone = accent == null ? ACCENT_NEUTRAL : accent;
    JPanel card = new JPanel(new BorderLayout(0, ui(2)));
    card.setBackground(PRESSED_BG);
    card.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(0, ui(3), 0, 0, tone),
        uiPadding(7, 10, 7, 10)));

    JLabel title = new JLabel(HubText.firstNonBlank(titleText, "Status"));
    title.setForeground(tone);
    title.setFont(title.getFont().deriveFont(Font.BOLD, uiFont(11f)));
    JLabel detail = new JLabel(HubText.firstNonBlank(detailText, "Ready"));
    detail.setForeground(TEXT_MUTED);
    detail.setFont(detail.getFont().deriveFont(Font.PLAIN, uiFont(9.5f)));
    card.add(title, BorderLayout.NORTH);
    card.add(detail, BorderLayout.CENTER);
    card.setMaximumSize(new Dimension(Integer.MAX_VALUE, ui(48)));
    card.setPreferredSize(uiDimension(310, 48));
    return card;
  }

  /** Sets the keyboard shortcut and returns the item. */
  static JMenuItem withAccelerator(JMenuItem item, int keyCode, int modifiers) {
    if (item != null) item.setAccelerator(KeyStroke.getKeyStroke(keyCode, modifiers));
    return item;
  }

  /** Returns the modifier for menu shortcuts: Command on a Mac, otherwise Control. */
  static int menuShortcutMask() {
    try {
      return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
    } catch (java.awt.HeadlessException ignored) {
      return java.awt.event.InputEvent.CTRL_DOWN_MASK;
    }
  }

  /** Returns the size with room for the help icon, if the item has one. */
  static Dimension contextHelpPreferredSize(JMenuItem item, Dimension base) {
    if (!hasContextHelp(item)) return base;
    return new Dimension(base.width + ui(24), base.height);
  }

  /** Draws the help icon, if the item has one, to the left of its shortcut or submenu arrow. */
  static void paintContextHelpIndicator(JMenuItem item, Graphics graphics) {
    if (!hasContextHelp(item)) return;
    Icon icon = uiIcon(CommandIcon.Kind.HELP, 16);
    int trailing = ui(7);
    if (item instanceof JMenu) trailing += ui(13);
    KeyStroke accelerator = item.getAccelerator();
    if (accelerator != null) {
      String modifier = java.awt.event.InputEvent.getModifiersExText(accelerator.getModifiers());
      String key = KeyEvent.getKeyText(accelerator.getKeyCode());
      String label = modifier.isBlank() ? key : modifier + "+" + key;
      trailing += item.getFontMetrics(item.getFont()).stringWidth(label) + ui(12);
    }
    int x = Math.max(ui(4), item.getWidth() - trailing - icon.getIconWidth());
    int y = Math.max(0, (item.getHeight() - icon.getIconHeight()) / 2);
    if (item.getModel().isArmed()) {
      Graphics2D glow = (Graphics2D) graphics.create();
      glow.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Color tone = item.getClientProperty("jvn.menu.accent") instanceof Color accent
          ? accent : Color.decode("#a9e5fb");
      glow.setColor(alpha(tone, 0.24f));
      glow.fillOval(x - ui(2), y - ui(2), icon.getIconWidth() + ui(4), icon.getIconHeight() + ui(4));
      glow.dispose();
    }
    icon.paintIcon(item, graphics, x, y);
  }

  /** Returns true if tooltips are on and the item has one. */
  static boolean hasContextHelp(JMenuItem item) {
    return ToolTipManager.sharedInstance().isEnabled()
        && item != null
        && item.getToolTipText() != null
        && !item.getToolTipText().isBlank();
  }

  /** Creates a tooltip with the Hub's look for the component. */
  static JToolTip hubToolTip(JComponent owner) {
    return new HubToolTip(owner);
  }

  /** A menu that shows a help icon if it has a tooltip. */
  static final class HelpMenu extends JMenu {
    /** Creates a menu. */
    HelpMenu(String text) {
      super(text);
    }

    @Override public Dimension getPreferredSize() {
      return contextHelpPreferredSize(this, super.getPreferredSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      paintContextHelpIndicator(this, graphics);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** A menu item that shows a help icon if it has a tooltip. */
  static final class HelpMenuItem extends JMenuItem {
    /** Creates a menu item. */
    HelpMenuItem(String text) {
      super(text);
    }

    @Override public Dimension getPreferredSize() {
      return contextHelpPreferredSize(this, super.getPreferredSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      paintContextHelpIndicator(this, graphics);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** A menu item with a check mark that shows a help icon if it has a tooltip. */
  static final class HelpCheckBoxMenuItem extends JCheckBoxMenuItem {
    /** Creates a menu item. */
    HelpCheckBoxMenuItem(String text, boolean selected) {
      super(text, selected);
    }

    @Override public Dimension getPreferredSize() {
      return contextHelpPreferredSize(this, super.getPreferredSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      paintContextHelpIndicator(this, graphics);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** One of several choices in a menu, with a help icon if it has a tooltip. */
  static final class HelpRadioButtonMenuItem extends JRadioButtonMenuItem {
    /** Creates a menu item. */
    HelpRadioButtonMenuItem(String text, boolean selected) {
      super(text, selected);
    }

    @Override public Dimension getPreferredSize() {
      return contextHelpPreferredSize(this, super.getPreferredSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      paintContextHelpIndicator(this, graphics);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** A check box with the Hub's tooltip. */
  static final class HelpCheckBox extends JCheckBox {
    /** Creates a check box. */
    HelpCheckBox(String text, boolean selected) {
      super(text, selected);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** A text field with the Hub's tooltip. */
  static final class HelpTextField extends JTextField {
    /** Creates a text field. */
    HelpTextField(String text) {
      super(text);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }
  }

  /** A tooltip with a help icon. */
  static final class HubToolTip extends JToolTip {
    private final Icon helpIcon = uiIcon(CommandIcon.Kind.HELP, 18);

    /** Creates a tooltip for the component. */
    HubToolTip(JComponent owner) {
      setComponent(owner);
      setOpaque(true);
      setBackground(BG);
      setForeground(TEXT_SOFT);
      setFont(getFont().deriveFont(Font.PLAIN, uiFont(11f)));
      setBorder(BorderFactory.createCompoundBorder(
          BorderFactory.createLineBorder(Color.decode("#345d78")),
          uiPadding(6, 31, 6, 10)));
    }

    @Override protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      int y = Math.max(0, (getHeight() - helpIcon.getIconHeight()) / 2);
      helpIcon.paintIcon(this, graphics, ui(7), y);
    }
  }
}
