package com.jvn.hub;

import static com.jvn.hub.HubMenus.*;
import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicToggleButtonUI;

import com.jvn.artwork.CommandIcon;

/**
 * The Hub's flat buttons, header icons and toggles.
 *
 * <p>Swing's own buttons would bring the colors of the look and feel with them. These draw their own background
 * and border from {@link HubTheme}, so that they look the same on every system.
 * <ul>
 * <li>{@link FlatButton} is the usual button with a text; {@link UpdateEngineButton} adds the number of new
 * engine commits.
 * <li>{@link #flatToggle} makes a toggle in the same style, for example for the lines and time ranges of a
 * graph.
 * <li>{@link HeaderIconButton}, {@link DeveloperModeToggleButton} and {@link SafeModeToggleButton} are the
 * icons in the window's header.
 * </ul>
 *
 * <p>The two mode buttons only show a mode; the caller switches it. Apart from the methods of
 * {@link UpdateEngineButton} that say otherwise, everything here is for the Swing thread.
 */
final class HubButtons {
  private HubButtons() {}

  /** Sets font, spacing and transparency, so that {@link #paintFlatButton} can draw the background. */
  static void styleFlatButton(AbstractButton button) {
    button.setHorizontalAlignment(SwingConstants.CENTER);
    button.setHorizontalTextPosition(SwingConstants.RIGHT);
    button.setFont(button.getFont().deriveFont(Font.PLAIN, uiFont(12f)));
    button.setBorder(uiPadding(10, 18, 10, 18));
    button.setContentAreaFilled(false);
    button.setBorderPainted(false);
    button.setFocusPainted(false);
    button.setOpaque(false);
    button.setRolloverEnabled(true);
  }

  /** Draws a button's background and border for its current state. {@code accent} colors the border. */
  static void paintFlatButton(Graphics g, AbstractButton button, Color accent) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    int arc = ui(6);
    int w = button.getWidth();
    int h = button.getHeight();

    Color fill;
    if (!button.isEnabled()) {
      fill = BG;
    } else if (button.getModel().isPressed()) {
      fill = PRESSED_BG;
    } else if (button.getModel().isRollover()) {
      fill = SELECTION_BG;
    } else {
      fill = BG_TOP;
    }
    Color upper = fill.equals(BG_TOP) ? PANEL_BG_TOP : lighten(fill, 0.035f);
    g2.setPaint(chromePaint(h, upper, fill));
    g2.fillRoundRect(0, 0, w, h, arc, arc);

    Color borderColor = accent;
    if (button.isFocusOwner() || (BORDER_NEUTRAL.equals(accent) && button.getModel().isRollover())) {
      borderColor = FOCUS_RING;
    }
    if (!button.isEnabled()) borderColor = BORDER_NEUTRAL;
    g2.setColor(borderColor);
    g2.setStroke(new BasicStroke(uiStroke(1f)));
    g2.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);

    g2.dispose();
  }

  /** Creates a toggle that is blue while selected. */
  static JToggleButton flatToggle(String text, boolean selected) {
    return flatToggle(text, selected, ACCENT_DEV);
  }

  /** Creates a toggle that has the {@code active} color while selected. */
  static JToggleButton flatToggle(String text, boolean selected, Color active) {
    var toggle = new JToggleButton(text, selected);
    // Keep the platform's selected-state fill from covering the Hub gradient.
    toggle.setUI(new BasicToggleButtonUI() {
      @Override public void paint(Graphics g, JComponent c) {
        paintFlatButton(g, toggle, toggle.isSelected() ? active : BORDER_NEUTRAL);
        super.paint(g, c);
      }
    });
    styleFlatButton(toggle);
    toggle.setForeground(selected ? active : TEXT_PRIMARY);
    toggle.addItemListener(e -> toggle.setForeground(toggle.isSelected() ? active : TEXT_PRIMARY));
    return toggle;
  }

  /** A flat button with an icon and an accent color. */
  static class FlatButton extends JButton {
    private final Color accent;

    /** Creates a button. The icon can be null, and a null accent means the neutral color. */
    FlatButton(String text, Icon icon, Color accentOrNull) {
      super(text);
      this.accent = accentOrNull != null ? accentOrNull : BORDER_NEUTRAL;
      if (icon != null) {
        setIcon(icon);
        setIconTextGap(ui(10));
      }
      styleFlatButton(this);
      setForeground(accentOrNull != null ? accentOrNull : TEXT_PRIMARY);
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }

    @Override
    protected void paintComponent(Graphics g) {
      paintFlatButton(g, this, accent);
      super.paintComponent(g);
    }
  }

  /** Update button that paints incoming commit count as a right-aligned badge. */
  static final class UpdateEngineButton extends FlatButton {
    private int incomingCount = -1;
    private boolean checking = false;

    /** Creates the button without a count. */
    UpdateEngineButton(String text, Icon icon) {
      super(text, icon, ACCENT_NEUTRAL);
      setBorder(uiPadding(10, 18, 10, 52));
    }

    /** Shows in the tooltip that commits are being counted. Can be called from any thread. */
    void setChecking(boolean checking) {
      SwingUtilities.invokeLater(() -> {
        this.checking = checking;
        if (checking && incomingCount < 0) {
          setToolTipText("Checking for incoming engine updates...");
        } else if (!checking) {
          refreshTooltip();
        }
        repaint();
      });
    }

    /** Shows the number of incoming commits, or none for -1, if it is unknown. Can be called from any thread. */
    void setIncomingCount(int count) {
      SwingUtilities.invokeLater(() -> {
        this.checking = false;
        this.incomingCount = count;
        refreshTooltip();
        repaint();
      });
    }

    /** Updates the tooltip for the current count. */
    private void refreshTooltip() {
      if (incomingCount > 0) {
        setToolTipText(incomingCount + " incoming commit" + (incomingCount == 1 ? "" : "s")
            + " available from " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ". Click to pull --rebase.");
      } else if (incomingCount == 0) {
        setToolTipText("Engine is up to date with " + EngineCheckout.ENGINE_UPDATE_REMOTE_REF + ".");
      } else {
        setToolTipText("Update Engine — incoming commit count unavailable.");
      }
    }

    @Override
    protected void paintComponent(Graphics g) {
      super.paintComponent(g);
      if (incomingCount <= 0) return;

      Graphics2D g2 = (Graphics2D) g.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

      String text = incomingCount > 99 ? "99+" : Integer.toString(incomingCount);
      Font badgeFont = getFont().deriveFont(Font.BOLD, uiFont(11f));
      g2.setFont(badgeFont);
      FontMetrics fm = g2.getFontMetrics();
      int textW = fm.stringWidth(text);
      int badgeH = ui(22);
      int badgeW = Math.max(ui(26), textW + ui(14));
      int badgeX = getWidth() - badgeW - ui(14);
      int badgeY = (getHeight() - badgeH) / 2;

      Color fill = isEnabled() ? ACCENT_GREEN : BORDER_NEUTRAL;
      g2.setColor(fill);
      g2.fillRoundRect(badgeX, badgeY, badgeW, badgeH, badgeH, badgeH);
      g2.setColor(BG);
      int textX = badgeX + (badgeW - textW) / 2;
      int textY = badgeY + badgeH - (badgeH - fm.getAscent() + fm.getDescent()) / 2 - ui(1);
      g2.drawString(text, textX, textY);
      g2.dispose();
    }
  }

  /** Toggleable Developer Mode header control; blue when active, muted when inactive. */
  static final class DeveloperModeToggleButton extends JToggleButton {
    /** Creates the button, switched off. */
    DeveloperModeToggleButton() {
      setDeveloperModeEnabled(false);
      setContentAreaFilled(false);
      setBorderPainted(false);
      setFocusPainted(false);
      setOpaque(false);
      setRolloverEnabled(true);
      setBorder(uiPadding(8, 8, 8, 8));
      setPreferredSize(uiDimension(40, 40));
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }

    /** Updates the button's look only. The caller changes the mode itself. */
    void setDeveloperModeEnabled(boolean enabled) {
      setSelected(enabled);
      setIcon(uiIcon(
          enabled ? CommandIcon.Kind.DEVELOPER_ACTIVE : CommandIcon.Kind.DEVELOPER, 24));
      setToolTipText(enabled
          ? "Developer Mode ON — tests and engineering launch flags are enabled"
          : "Developer Mode OFF — click to show developer actions");
      repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D h = (Graphics2D) g.create();
      h.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      if (getModel().isRollover() || getModel().isPressed()) {
        paintHeaderHoverBackdrop(h, this, getModel().isPressed());
      }
      if (isSelected()) {
        h.setColor(alpha(ACCENT_DEV, getModel().isPressed() ? 0.26f : getModel().isRollover() ? 0.20f : 0.14f));
        h.fillRoundRect(0, 0, getWidth(), getHeight(), ui(10), ui(10));
        h.setColor(alpha(ACCENT_DEV, 0.70f));
        h.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ui(10), ui(10));
      }
      h.dispose();
      super.paintComponent(g);
    }
  }

  /** Toggleable Safe Mode header control; amber when active, muted when inactive. */
  static final class SafeModeToggleButton extends JToggleButton {
    /** Creates the button, switched off. */
    SafeModeToggleButton() {
      setSafeModeEnabled(false);
      setContentAreaFilled(false);
      setBorderPainted(false);
      setFocusPainted(false);
      setOpaque(false);
      setRolloverEnabled(true);
      setBorder(uiPadding(8, 8, 8, 8));
      setPreferredSize(uiDimension(40, 40));
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }

    /** Updates the button's look only. The caller changes the mode itself. */
    void setSafeModeEnabled(boolean enabled) {
      setSelected(enabled);
      setIcon(uiIcon(
          enabled ? CommandIcon.Kind.SAFE_ACTIVE : CommandIcon.Kind.SAFE, 24));
      setToolTipText(enabled
          ? "Safe Mode ON — launches use safe-mode flags; Update Engine uses guarded Git recovery"
          : "Safe Mode OFF — click to launch with safe-mode flags; Update Engine uses normal Git update");
      repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D h = (Graphics2D) g.create();
      h.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      if (getModel().isRollover() || getModel().isPressed()) {
        paintHeaderHoverBackdrop(h, this, getModel().isPressed());
      }
      if (isSelected()) {
        h.setColor(alpha(ACCENT_SAFE, getModel().isPressed() ? 0.26f : getModel().isRollover() ? 0.20f : 0.14f));
        h.fillRoundRect(0, 0, getWidth(), getHeight(), ui(10), ui(10));
        h.setColor(alpha(ACCENT_SAFE, 0.70f));
        h.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ui(10), ui(10));
      }
      h.dispose();
      super.paintComponent(g);
    }
  }

  /** Borderless header utility button with the shared Hub hover treatment. */
  static class HeaderIconButton extends JButton {
    /** Creates a button that shows only an icon. */
    HeaderIconButton(Icon icon, String tooltip) {
      setIcon(icon);
      setToolTipText(tooltip);
      setContentAreaFilled(false);
      setBorderPainted(false);
      setFocusPainted(false);
      setOpaque(false);
      setRolloverEnabled(true);
      setBorder(uiPadding(8, 8, 8, 8));
      setPreferredSize(uiDimension(40, 40));
    }

    @Override public JToolTip createToolTip() {
      return hubToolTip(this);
    }

    @Override
    protected void paintComponent(Graphics g) {
      if (getModel().isRollover() || getModel().isPressed()) {
        Graphics2D h = (Graphics2D) g.create();
        h.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        paintHeaderHoverBackdrop(h, this, getModel().isPressed());
        h.dispose();
      }
      super.paintComponent(g);
    }
  }

  /** Draws a soft round glow behind the icon. */
  static void paintHeaderHoverBackdrop(Graphics2D g, JComponent component, boolean pressed) {
    float radius = ui(17);
    float centerX = component.getWidth() / 2.0f;
    float centerY = component.getHeight() / 2.0f + ui(1);
    float strength = pressed ? 0.34f : 0.24f;
    RadialGradientPaint shadow = new RadialGradientPaint(
        new Point2D.Float(centerX, centerY),
        radius,
        new float[]{0.0f, 0.48f, 0.76f, 1.0f},
        new Color[]{
            alpha(Color.WHITE, strength),
            alpha(Color.WHITE, strength * 0.72f),
            alpha(Color.WHITE, strength * 0.24f),
            alpha(Color.WHITE, 0.0f)
        });
    g.setPaint(shadow);
    g.fillOval(
        Math.round(centerX - radius),
        Math.round(centerY - radius),
        Math.round(radius * 2.0f),
        Math.round(radius * 2.0f));
  }
}
