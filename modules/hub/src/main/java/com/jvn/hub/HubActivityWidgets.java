package com.jvn.hub;

import static com.jvn.hub.HubTheme.*;
import static com.jvn.hub.HubUiScale.*;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JPanel;

import com.jvn.artwork.CommandIcon;

/** The widgets that show progress of a running Hub task. */
final class HubActivityWidgets {
  private HubActivityWidgets() {}

  enum StepStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED
  }

  /** Paints launch progress behind the activity header and auto-scrolling step list. */
  static final class ActivityProgressPanel extends JPanel {
    private double progress = 0.0;
    private Color tone = ACCENT_NEUTRAL;
    private boolean active = false;

    ActivityProgressPanel(LayoutManager layout) {
      super(layout);
      setOpaque(true);
    }

    void setProgress(double value) {
      double next = Double.isFinite(value) ? Math.max(0.0, Math.min(1.0, value)) : 0.0;
      if (Math.abs(progress - next) < 0.001) return;
      progress = next;
      repaint();
    }

    double progress() {
      return progress;
    }

    void setTone(Color color, boolean active) {
      tone = color == null ? ACCENT_NEUTRAL : color;
      this.active = active;
      repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
      super.paintComponent(g);
      if (progress <= 0.001 || getWidth() <= 0 || getHeight() <= 0) return;

      Graphics2D g2 = (Graphics2D) g.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Shape oldClip = g2.getClip();
      RoundRectangle2D clip = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), ui(14), ui(14));
      g2.setClip(clip);

      int fillWidth = Math.max(1, (int) Math.round(getWidth() * progress));
      float alpha = active ? 0.22f : 0.16f;
      g2.setPaint(new LinearGradientPaint(
          0f,
          0f,
          Math.max(1f, fillWidth),
          0f,
          new float[] {0f, 1f},
          new Color[] {withAlpha(tone, alpha), withAlpha(tone, Math.max(0.08f, alpha * 0.58f))}));
      g2.fillRect(0, 0, fillWidth, getHeight());

      g2.setPaint(new LinearGradientPaint(
          0f,
          0f,
          0f,
          Math.max(1f, getHeight()),
          new float[] {0f, 0.55f, 1f},
          new Color[] {
              withAlpha(Color.WHITE, active ? 0.045f : 0.025f),
              withAlpha(Color.WHITE, 0.0f),
              withAlpha(Color.BLACK, 0.10f)
          }));
      g2.fillRect(0, 0, fillWidth, getHeight());

      g2.setClip(oldClip);
      g2.dispose();
    }

    private static Color withAlpha(Color color, float alpha) {
      if (color == null) color = ACCENT_NEUTRAL;
      return new Color(
          color.getRed(),
          color.getGreen(),
          color.getBlue(),
          Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f));
    }
  }

  /** Checklist-style progress surface for long hub actions. */
  static final class StepListPanel extends JComponent {
    private static final int ROW_HEIGHT = ui(22);
    private static final int TOP_BLUR_BAND = ui(46);

    private final List<String> steps = new ArrayList<>();
    private final List<StepStatus> statuses = new ArrayList<>();
    private final javax.swing.Timer scrollTimer;
    private double scrollOffset = 0.0;
    private double targetScrollOffset = 0.0;

    StepListPanel() {
      setOpaque(true);
      setBackground(PANEL_BG);
      setPreferredSize(uiDimension(0, 62));
      setMinimumSize(uiDimension(0, 62));
      scrollTimer = new javax.swing.Timer(16, e -> animateScroll());
    }

    void setSteps(List<String> newSteps) {
      steps.clear();
      statuses.clear();
      scrollOffset = 0.0;
      targetScrollOffset = 0.0;
      if (scrollTimer.isRunning()) scrollTimer.stop();
      if (newSteps != null) {
        for (String step : newSteps) {
          if (step == null || step.isBlank()) continue;
          steps.add(step.trim());
          statuses.add(StepStatus.PENDING);
        }
      }
      repaint();
    }

    int stepCount() {
      return steps.size();
    }

    StepStatus statusAt(int index) {
      if (index < 0 || index >= statuses.size()) return StepStatus.PENDING;
      return statuses.get(index);
    }

    String stepAt(int index) {
      if (index < 0 || index >= steps.size()) return "";
      return steps.get(index);
    }

    void setStatus(int index, StepStatus status) {
      if (index < 0 || index >= statuses.size()) return;
      statuses.set(index, status == null ? StepStatus.PENDING : status);
      retargetScroll();
      repaint();
    }

    double progressFraction() {
      if (statuses.isEmpty()) return 0.0;
      double units = 0.0;
      for (StepStatus status : statuses) {
        if (status == StepStatus.DONE || status == StepStatus.FAILED) {
          units += 1.0;
        } else if (status == StepStatus.RUNNING) {
          units += 0.55;
        }
      }
      return Math.max(0.0, Math.min(1.0, units / statuses.size()));
    }

    @Override
    protected void paintComponent(Graphics g) {
      super.paintComponent(g);
      Graphics2D g2 = (Graphics2D) g.create();
      g2.setColor(getBackground());
      g2.fillRect(0, 0, getWidth(), getHeight());
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      Shape oldClip = g2.getClip();
      g2.clipRect(0, 0, getWidth(), getHeight());

      Font stepFont = getFont().deriveFont(Font.PLAIN, uiFont(10f));
      g2.setFont(stepFont);
      FontMetrics fm = g2.getFontMetrics();

      BufferedImage blurredDoneLayer = null;
      Graphics2D blurG = null;
      if (getWidth() > 0 && getHeight() > 0) {
        blurredDoneLayer = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);
        blurG = blurredDoneLayer.createGraphics();
        blurG.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        blurG.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        blurG.setFont(stepFont);
        blurG.clipRect(0, 0, getWidth(), Math.min(getHeight(), TOP_BLUR_BAND));
      }

      for (int i = 0; i < steps.size(); i++) {
        StepStatus status = statuses.get(i);
        int yTop = (int) Math.round(i * ROW_HEIGHT - scrollOffset);
        int yCenter = yTop + ROW_HEIGHT / 2;
        if (yTop > getHeight() + ROW_HEIGHT || yTop + ROW_HEIGHT < -ROW_HEIGHT) continue;

        boolean blurCompleted = status == StepStatus.DONE && yTop < TOP_BLUR_BAND;
        if (blurCompleted && blurG != null) {
          drawStepRow(blurG, i, yCenter, fm, 0.68f, true);
        } else {
          drawStepRow(g2, i, yCenter, fm, 1.0f, false);
        }
      }

      if (blurG != null) {
        blurG.dispose();
        BufferedImage softened = soften(blurredDoneLayer);
        g2.drawImage(softened, 0, 0, null);
        paintTopVeil(g2);
      }
      g2.setClip(oldClip);
      g2.dispose();
    }

    private void drawStepRow(Graphics2D g2, int index, int y, FontMetrics fm, float alpha, boolean softened) {
      StepStatus status = statuses.get(index);
      CommandIcon icon = uiIcon(switch (status) {
        case DONE -> CommandIcon.Kind.CHECK;
        case RUNNING -> CommandIcon.Kind.RUNNING;
        case FAILED -> CommandIcon.Kind.ERROR;
        case PENDING -> CommandIcon.Kind.PENDING;
      }, 16);
      int cx = ui(8);
      int radius = icon.getIconWidth() / 2;
      if (index < steps.size() - 1) {
        g2.setColor(alpha(BORDER_NEUTRAL, softened ? 0.24f : 0.75f));
        g2.setStroke(new BasicStroke(uiStroke(1.2f)));
        g2.drawLine(cx, y + radius, cx, y + ROW_HEIGHT - radius);
      }
      Graphics2D symbol = (Graphics2D) g2.create();
      try {
        symbol.setComposite(AlphaComposite.SrcOver.derive(alpha));
        icon.paintIcon(this, symbol, cx - radius, y - radius);
      } finally {
        symbol.dispose();
      }

      g2.setColor(alpha(status == StepStatus.PENDING ? TEXT_MUTED : TEXT_SOFT, softened ? 0.54f : alpha));
      String text = steps.get(index);
      int textX = ui(22);
      int maxW = Math.max(ui(20), getWidth() - textX - ui(4));
      while (fm.stringWidth(text) > maxW && text.length() > 4) {
        text = text.substring(0, text.length() - 4) + "...";
      }
      g2.drawString(text, textX, y + (fm.getAscent() - fm.getDescent()) / 2 - ui(1));
    }

    private void paintTopVeil(Graphics2D g2) {
      int band = Math.min(getHeight(), TOP_BLUR_BAND);
      if (band <= 0) return;
      g2.setPaint(new LinearGradientPaint(
          0f,
          0f,
          0f,
          band,
          new float[] {0f, 1f},
          new Color[] {alpha(PANEL_BG, 0.38f), alpha(PANEL_BG, 0.02f)}));
      g2.fillRect(0, 0, getWidth(), band);
    }

    private void retargetScroll() {
      int focus = focusedStepIndex();
      int visibleRows = Math.max(1, getHeight() / ROW_HEIGHT);
      double desired = Math.max(0, (focus - Math.max(1, visibleRows - 2)) * ROW_HEIGHT);
      double max = Math.max(0, steps.size() * ROW_HEIGHT - getHeight());
      targetScrollOffset = Math.max(0, Math.min(max, desired));
      if (!scrollTimer.isRunning()) scrollTimer.start();
    }

    private int focusedStepIndex() {
      for (int i = 0; i < statuses.size(); i++) {
        if (statuses.get(i) == StepStatus.RUNNING || statuses.get(i) == StepStatus.FAILED) return i;
      }
      for (int i = 0; i < statuses.size(); i++) {
        if (statuses.get(i) == StepStatus.PENDING) return i;
      }
      return Math.max(0, statuses.size() - 1);
    }

    private void animateScroll() {
      double delta = targetScrollOffset - scrollOffset;
      if (Math.abs(delta) < 0.35) {
        scrollOffset = targetScrollOffset;
        scrollTimer.stop();
      } else {
        scrollOffset += delta * 0.18;
      }
      repaint();
    }

    private static BufferedImage soften(BufferedImage source) {
      if (source == null) return null;
      float ninth = 1f / 9f;
      float[] kernel = {
          ninth, ninth, ninth,
          ninth, ninth, ninth,
          ninth, ninth, ninth
      };
      return new java.awt.image.ConvolveOp(
          new java.awt.image.Kernel(3, 3, kernel),
          java.awt.image.ConvolveOp.EDGE_NO_OP,
          null).filter(source, null);
    }
  }

  /** Compact indeterminate spinner used in place of terminal-style output. */
  static final class ActivitySpinner extends JComponent {
    private int frame = 0;
    private boolean active = false;

    ActivitySpinner() {
      setOpaque(false);
      Dimension size = uiDimension(24, 24);
      setPreferredSize(size);
      setMinimumSize(size);
      setMaximumSize(size);
    }

    void setActive(boolean active) {
      this.active = active;
      if (!active) frame = 0;
      repaint();
    }

    void tick() {
      if (!active) return;
      frame = (frame + 1) % 12;
      repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      int size = Math.min(getWidth(), getHeight());
      if (size <= 0) return;
      int x = (getWidth() - size) / 2;
      int y = (getHeight() - size) / 2;
      if (active) CommandIcon.paintSpinner((Graphics2D) graphics, x, y, size, frame);
      else CommandIcon.of(CommandIcon.Kind.IDLE, size).paintIcon(this, graphics, x, y);
    }
  }
}
