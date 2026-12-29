package com.jvn.hub;

import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JScrollBar;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicSpinnerUI;

import com.jvn.artwork.CommandIcon;

/**
 * The Hub's look for combo boxes, spinners and scroll bars.
 *
 * <p>The three {@code style} methods change an existing Swing control and are what other classes call. They
 * install the UI delegates, renderer and arrow buttons that are defined here, whose colors come from
 * {@link HubTheme}. The operating system's own look would otherwise show through in the arrows and popups.
 *
 * <p>Style a control after giving it its editor or renderer, because these methods replace or restyle them. For
 * use on the Swing thread.
 */
final class HubInputs {
  private HubInputs() {}

  /** Applies the Hub's look. Null is ignored. */
  static void styleScrollBar(JScrollBar bar) {
    if (bar == null) return;
    bar.setUI(new HubAeroControls.ScrollBarUi(ui(17)));
    bar.setOpaque(true);
    bar.setBackground(BG);
    bar.setBorder(BorderFactory.createEmptyBorder());
    bar.setPreferredSize(uiDimension(17, 17));
    bar.setUnitIncrement(ui(16));
  }

  /** Applies the Hub's look and replaces the renderer of the list. */
  static <T> void styleHubComboBox(JComboBox<T> combo, Dimension preferredSize) {
    combo.setRenderer(new HubComboBoxRenderer());
    combo.setUI(new HubComboBoxUI());
    combo.setOpaque(true);
    combo.setBackground(BG);
    combo.setForeground(TEXT_PRIMARY);
    combo.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
    combo.setFont(combo.getFont().deriveFont(Font.PLAIN, uiFont(12f)));
    combo.setPreferredSize(preferredSize);
  }

  /** Applies the Hub's look to the spinner and its text field. */
  static void styleHubSpinner(JSpinner spinner, Dimension preferredSize) {
    spinner.setUI(new HubSpinnerUI());
    spinner.setOpaque(true);
    spinner.setBackground(BG);
    spinner.setForeground(TEXT_PRIMARY);
    spinner.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
    spinner.setPreferredSize(preferredSize);
    if (spinner.getEditor() instanceof JSpinner.DefaultEditor defaultEditor) {
      JTextField field = defaultEditor.getTextField();
      defaultEditor.setOpaque(true);
      defaultEditor.setBackground(BG);
      defaultEditor.setBorder(null);
      field.setOpaque(true);
      field.setBackground(BG);
      field.setForeground(TEXT_PRIMARY);
      field.setCaretColor(TEXT_PRIMARY);
      field.setSelectionColor(HOVER_BG);
      field.setSelectedTextColor(TEXT_PRIMARY);
      field.setDisabledTextColor(TEXT_MUTED);
      field.setHorizontalAlignment(SwingConstants.RIGHT);
      field.setBorder(uiPadding(0, 8, 0, 8));
      field.setFont(field.getFont().deriveFont(Font.PLAIN, uiFont(12f)));
    }
  }

  /** Basic combo delegate with a host-independent popup and arrow button. */
  static final class HubComboBoxUI extends BasicComboBoxUI {
    @Override
    protected JButton createArrowButton() {
      return new HubComboArrowButton();
    }

    @Override
    protected BasicComboPopup createPopup() {
      BasicComboPopup result = new BasicComboPopup(comboBox);
      result.setBorder(BorderFactory.createLineBorder(BORDER_NEUTRAL));
      result.getList().setBackground(BG);
      result.getList().setForeground(TEXT_PRIMARY);
      result.getList().setSelectionBackground(HOVER_BG);
      result.getList().setSelectionForeground(TEXT_PRIMARY);
      return result;
    }

    @Override
    public void paintCurrentValueBackground(Graphics graphics, Rectangle bounds, boolean focused) {
      graphics.setColor(comboBox.isEnabled() ? BG : PANEL_BG);
      graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
    }
  }

  /** Draws the entries of a combo box. */
  static final class HubComboBoxRenderer extends DefaultListCellRenderer {
    @Override
    public Component getListCellRendererComponent(
        JList<?> list,
        Object value,
        int index,
        boolean selected,
        boolean focused) {
      super.getListCellRendererComponent(list, value, index, selected, focused);
      setOpaque(true);
      setBackground(selected ? HOVER_BG : BG);
      setForeground(list.isEnabled() ? TEXT_PRIMARY : TEXT_MUTED);
      setBorder(uiPadding(6, 9, 6, 9));
      return this;
    }
  }

  /** The button that opens a combo box. */
  static final class HubComboArrowButton extends JButton {
    /** Creates the button. */
    HubComboArrowButton() {
      setName("ComboBox.arrowButton");
      setFocusable(false);
      setBorderPainted(false);
      setContentAreaFilled(false);
      setRolloverEnabled(true);
      setPreferredSize(uiDimension(30, 32));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g2 = (Graphics2D) graphics.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      ButtonModel model = getModel();
      Color fill = model.isPressed() ? PRESSED_BG : model.isRollover() ? HOVER_BG : PANEL_BG;
      if (!isEnabled()) fill = BG;
      g2.setColor(fill);
      g2.fillRect(0, 0, getWidth(), getHeight());
      g2.setColor(BORDER_NEUTRAL);
      g2.drawLine(0, 0, 0, getHeight());

      Icon arrow = uiIcon(CommandIcon.Kind.ARROW_DOWN, 12);
      arrow.paintIcon(this, g2, (getWidth() - arrow.getIconWidth()) / 2,
          (getHeight() - arrow.getIconHeight()) / 2);
      g2.dispose();
    }
  }

  /** Plain graphite spinner delegate with host-independent arrow controls. */
  static final class HubSpinnerUI extends BasicSpinnerUI {
    @Override
    protected Component createNextButton() {
      JButton button = new HubSpinnerArrowButton(true);
      installNextButtonListeners(button);
      return button;
    }

    @Override
    protected Component createPreviousButton() {
      JButton button = new HubSpinnerArrowButton(false);
      installPreviousButtonListeners(button);
      return button;
    }
  }

  /** One of the two buttons of a spinner. */
  static final class HubSpinnerArrowButton extends JButton {
    private final boolean pointsUp;

    /** Creates the upper or the lower button. */
    HubSpinnerArrowButton(boolean pointsUp) {
      this.pointsUp = pointsUp;
      setName(pointsUp ? "Spinner.nextButton" : "Spinner.previousButton");
      setFocusable(false);
      setBorderPainted(false);
      setContentAreaFilled(false);
      setRolloverEnabled(true);
      setPreferredSize(uiDimension(24, 16));
      setMinimumSize(uiDimension(20, 12));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g2 = (Graphics2D) graphics.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      ButtonModel model = getModel();
      Color fill = model.isPressed() ? PRESSED_BG : model.isRollover() ? HOVER_BG : PANEL_BG;
      if (!isEnabled()) fill = BG;
      g2.setColor(fill);
      g2.fillRect(0, 0, getWidth(), getHeight());
      g2.setColor(BORDER_NEUTRAL);
      g2.drawLine(0, 0, 0, getHeight());
      if (pointsUp) g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);

      Icon arrow = uiIcon(pointsUp ? CommandIcon.Kind.ARROW_UP : CommandIcon.Kind.ARROW_DOWN, 12);
      arrow.paintIcon(this, g2, (getWidth() - arrow.getIconWidth()) / 2,
          (getHeight() - arrow.getIconHeight()) / 2);
      g2.dispose();
    }
  }
}
