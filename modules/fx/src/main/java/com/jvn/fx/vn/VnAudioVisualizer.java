package com.jvn.fx.vn;

import static com.jvn.fx.vn.VnColors.parseColor;
import static com.jvn.fx.vn.VnStateVariables.readBooleanVariable;
import static com.jvn.fx.vn.VnStateVariables.readDoubleVariable;
import static com.jvn.fx.vn.VnStateVariables.readStringVariable;

import java.util.Arrays;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.math.Scalars;
import com.jvn.core.vn.VnAudioVisualizerConfig;
import com.jvn.core.vn.VnState;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/**
 * Animates and draws the music spectrum as a row of bars.
 *
 * <p>The bars don't jump to a new spectrum but follow it like springs: they overshoot a little, leave marks at
 * their peaks that fall slowly, and glow on a beat. If the music stops or its data gets too old, they sink to
 * zero instead of freezing.
 *
 * <p>The animation advances by one step for each drawn frame, not by time. The story and the title screen share
 * the same bars. A story controls the look with the {@code ui.audioVisualizer...} variables, see
 * {@link VnAudioVisualizerConfig}.
 */
final class VnAudioVisualizer {
  private final GraphicsContext gc;
  private final DrawCallStats drawCallStats;
  /** Height of each bar as it is drawn, 0 through 1. */
  private final double[] levels = new double[VnAudioVisualizerConfig.MAX_BARS];
  /** Height of each bar according to the newest spectrum, which {@link #levels} moves towards. */
  private final double[] targets = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] levelVelocities = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] peakLevels = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] peakVelocities = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] widthMultipliers = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] widthVelocities = new double[VnAudioVisualizerConfig.MAX_BARS];
  private final double[] glowLevels = new double[VnAudioVisualizerConfig.MAX_BARS];
  /** Strength of the bass in the last frames, used to recognize a beat. */
  private final double[] bassHistory = new double[12];
  private int bassHistoryIndex = 0;
  private long lastBeatAtNanos = 0L;
  private double beatFlashIntensity = 0.0;
  /** Current hue in degrees while the colors change by themselves. */
  private double hue = 182.0;

  /**
   * Creates a visualizer whose bars are at zero.
   *
   * @param gc context to draw on
   * @param drawCallStats counts the drawing of the bars
   */
  VnAudioVisualizer(GraphicsContext gc, DrawCallStats drawCallStats) {
    this.gc = gc;
    this.drawCallStats = drawCallStats;
    Arrays.fill(widthMultipliers, 1.0);
  }

  /**
   * Draws the bars so that they stand on the top edge of the text box. If they are turned off or there is no
   * sound, nothing is drawn, but they continue to sink.
   *
   * @param audio audio whose music is shown, or {@code null} for silence
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param textBoxY top edge of the text box in pixels
   * @param settings look of the bars in this frame
   */
  void render(AudioFacade audio, double width, double height, double textBoxY, Settings settings) {
    if (!settings.enabled()) {
      decay(0.86, true);
      return;
    }
    drawCallStats.incrementOther();
    int activeBars = settings.bars();
    if (activeBars <= 0) {
      decay(0.86, true);
      return;
    }
    double maxLevel = sample(audio, activeBars, false);
    if (maxLevel < 0.015) return;

    double regionBottom = Math.min(height, textBoxY - 2.0);
    if (regionBottom <= 8.0) return;
    double regionHeight = Math.max(24.0, regionBottom * settings.heightFactor());
    double regionTop = Math.max(0.0, regionBottom - regionHeight);
    double sidePadding = Math.max(0.0, width * 0.018);
    double regionWidth = Math.max(1.0, width - sidePadding * 2.0);
    if (regionWidth <= 8.0) return;

    Palette palette = resolvePalette(settings, maxLevel);

    gc.save();
    gc.setGlobalAlpha(1.0);
    drawBackdrop(settings, palette, sidePadding, regionTop, regionWidth, regionHeight, regionBottom);
    drawBars(settings, palette, activeBars, sidePadding, regionWidth, regionTop, regionBottom, regionHeight);
    gc.restore();
  }

  /**
   * Draws the spectrum bars as a quiet layer over the title artwork. They stand on the bottom edge and have
   * fixed colors.
   *
   * @param audio audio whose music is shown, or {@code null} for silence
   * @param width width of the scene in pixels
   * @param height height of the scene in pixels
   * @param opacity opacity from 0 through 1; at 0 nothing is drawn or animated
   */
  void renderTitle(AudioFacade audio, double width, double height, double opacity) {
    if (opacity <= 0.0 || width <= 8.0 || height <= 8.0) return;
    Settings settings = new Settings(
        true, VnAudioVisualizerConfig.DEFAULT_BARS, VnAudioVisualizerConfig.STYLE_MINIMAL,
        "#805A4A", "#B1856E", opacity, false, .33, VnAudioVisualizerConfig.DEFAULT_Z);
    double maxLevel = sample(audio, settings.bars(), true);
    if (maxLevel < 0.015) return;

    double sidePadding = width * .07;
    double regionBottom = height;
    double regionHeight = height * settings.heightFactor();
    Palette palette = resolvePalette(settings, maxLevel);
    gc.save();
    drawBars(settings, palette, settings.bars(), sidePadding, width - sidePadding * 2.0,
        regionBottom - regionHeight, regionBottom, regionHeight);
    gc.restore();
  }

  /**
   * Advances the bars by one frame, towards the current spectrum or towards zero.
   *
   * @param activeBars how many bars are shown
   * @param titleSpectrum whether to put the bass in the middle, as on the title screen
   * @return height of the highest bar, 0 through 1
   */
  private double sample(AudioFacade audio, int activeBars, boolean titleSpectrum) {
    if (audio == null) {
      decay(0.86, true);
      return 0.0;
    }

    float[] magnitudes = audio.getBgmSpectrumMagnitudes();
    long updatedAt = audio.getBgmSpectrumUpdatedAtNanos();
    long nowNs = System.nanoTime();
    boolean hasFreshData = magnitudes != null
        && magnitudes.length > 0
        && (updatedAt <= 0L || (nowNs - updatedAt) <= VnAudioVisualizerConfig.STALE_NS);

    if (hasFreshData) {
      if (titleSpectrum) {
        mapTitleSpectrumToTargets(magnitudes, activeBars);
      } else {
        mapSpectrumToTargets(magnitudes, targets, activeBars);
      }
      updateBars(activeBars);
    } else {
      decay(0.9, false);
      clearInactiveBars(activeBars);
    }

    double maxLevel = 0.0;
    for (int i = 0; i < activeBars; i++) {
      double level = levels[i];
      if (level > maxLevel) maxLevel = level;
    }
    return maxLevel;
  }

  /** Moves all bars, their peaks, widths and glow by one step towards the targets. */
  private void updateBars(int activeBars) {
    boolean beat = detectBeat(activeBars);
    beatFlashIntensity = beat ? 1.0 : beatFlashIntensity * 0.90;

    for (int i = 0; i < activeBars; i++) {
      double target = targets[i];
      double diff = target - levels[i];

      levelVelocities[i] = (levelVelocities[i] + diff * 0.28) * 0.84;
      levels[i] = Scalars.clampFinite(levels[i] + levelVelocities[i], 0.0, 1.0);
      if (Math.abs(diff) < 0.015) {
        levels[i] = Scalars.clampFinite(levels[i] * 0.82 + target * 0.18, 0.0, 1.0);
      }

      if (levels[i] > peakLevels[i]) {
        peakLevels[i] = levels[i];
        peakVelocities[i] = 0.0;
        glowLevels[i] = Math.max(glowLevels[i], 0.18 + levels[i] * 0.82);
      } else {
        peakVelocities[i] += 0.012 + (1.0 - levels[i]) * 0.010;
        peakLevels[i] = Math.max(levels[i], peakLevels[i] - peakVelocities[i] * 0.045);
      }

      double targetWidth = 0.70 + Math.pow(levels[i], 0.72) * 0.62;
      widthVelocities[i] = (widthVelocities[i]
          + (targetWidth - widthMultipliers[i]) * 0.22) * 0.86;
      widthMultipliers[i] = Scalars.clampFinite(widthMultipliers[i] + widthVelocities[i], 0.62, 1.42);
      glowLevels[i] *= 0.91;

      if (beat) {
        glowLevels[i] = Math.max(glowLevels[i], 0.28 + levels[i] * 0.45);
        widthMultipliers[i] = Scalars.clampFinite(widthMultipliers[i] + 0.06, 0.62, 1.42);
      }
    }

    clearInactiveBars(activeBars);
  }

  /**
   * Returns whether the bass is now clearly stronger than in the last frames. Two beats are at least 180
   * milliseconds apart.
   */
  private boolean detectBeat(int activeBars) {
    int bassBars = Math.min(6, activeBars);
    if (bassBars <= 0) return false;

    double bassEnergy = 0.0;
    for (int i = 0; i < bassBars; i++) {
      bassEnergy += targets[i];
    }
    bassEnergy /= bassBars;

    double average = 0.0;
    for (double value : bassHistory) {
      average += value;
    }
    average /= bassHistory.length;

    bassHistory[bassHistoryIndex] = bassEnergy;
    bassHistoryIndex = (bassHistoryIndex + 1) % bassHistory.length;

    long nowNs = System.nanoTime();
    double threshold = average * 1.35 + 0.06;
    if (bassEnergy > threshold && (nowNs - lastBeatAtNanos) > 180_000_000L) {
      lastBeatAtNanos = nowNs;
      return true;
    }
    return false;
  }

  /**
   * Returns the colors for this frame. If the story doesn't set one, the hue changes slowly and faster with
   * loud music.
   */
  private Palette resolvePalette(Settings settings, double maxLevel) {
    boolean cycleColors = VnAudioVisualizerConfig.isAutoToken(settings.colorToken());
    if (cycleColors) {
      hue += 0.55 + maxLevel * 0.45 + beatFlashIntensity * 0.30;
      while (hue >= 360.0) hue -= 360.0;
    }

    Color base = cycleColors
        ? Color.hsb(hue, 0.76, 1.0)
        : parseColor(settings.colorToken(), Color.web("#7DE2FF"));
    Color accent = VnAudioVisualizerConfig.isAutoToken(settings.accentToken())
        ? base.interpolate(Color.WHITE, 0.36)
        : parseColor(settings.accentToken(), base.interpolate(Color.WHITE, 0.36));
    return new Palette(base, accent, base.darker().darker());
  }

  /**
   * Draws the faint background of the bars, the line that they stand on, and a flash on a beat in the dynamic
   * style.
   */
  private void drawBackdrop(
      Settings settings,
      Palette palette,
      double x,
      double regionTop,
      double regionWidth,
      double regionHeight,
      double regionBottom) {
    gc.setFill(new LinearGradient(
        0, regionTop, 0, regionBottom,
        false, CycleMethod.NO_CYCLE,
        new Stop(0.0, palette.base().deriveColor(0, 1.0, 1.12, settings.alpha() * 0.12)),
        new Stop(0.42, palette.base().deriveColor(0, 1.0, 1.0, settings.alpha() * 0.03)),
        new Stop(1.0, Color.TRANSPARENT)));
    gc.fillRect(x, regionTop, regionWidth, regionHeight);

    if (beatFlashIntensity > 0.02 && VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style())) {
      gc.setFill(palette.accent().deriveColor(0, 1.0, 1.0, settings.alpha() * 0.08 * beatFlashIntensity));
      gc.fillRect(x, regionTop, regionWidth, regionHeight);
    }

    gc.setStroke(palette.accent().deriveColor(0, 1.0, 1.0, settings.alpha() * 0.28));
    gc.setLineWidth(1.0);
    gc.strokeLine(x, regionBottom + 0.5, x + regionWidth, regionBottom + 0.5);
  }

  /**
   * Draws the bars. The dynamic style adds changing widths, glow, marks at the peaks and a line along the tops;
   * the minimal style draws only the bars.
   */
  private void drawBars(
      Settings settings,
      Palette palette,
      int activeBars,
      double sidePadding,
      double regionWidth,
      double regionTop,
      double regionBottom,
      double regionHeight) {
    double bandWidth = regionWidth / activeBars;
    double baseBarWidth = bandWidth * (VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style()) ? 0.76 : 0.68);
    boolean traceStarted = false;

    if (VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style())) {
      gc.setStroke(palette.accent().deriveColor(0, 1.0, 1.0, settings.alpha() * 0.52));
      gc.setLineWidth(1.8);
      gc.beginPath();
    }

    for (int i = 0; i < activeBars; i++) {
      double level = levels[i];
      if (level <= 0.002) continue;

      double normalized = Math.pow(level, VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style()) ? 0.68 : 0.78);
      double barHeight = Math.max(2.0, normalized * regionHeight);
      double widthMultiplier = VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style()) ? widthMultipliers[i] : 1.0;
      double actualWidth = Scalars.clampFinite(baseBarWidth * widthMultiplier, 1.0, Math.max(1.0, bandWidth - 0.6));
      double barX = sidePadding + i * bandWidth + (bandWidth - actualWidth) * 0.5;
      double barY = regionBottom - barHeight;

      Color barBase = palette.base().interpolate(palette.accent(), (i / (double) Math.max(1, activeBars - 1)) * 0.24);
      Color barTop = barBase.interpolate(palette.accent(), 0.46).interpolate(Color.WHITE, Math.min(0.28, level * 0.24));
      Color barBottom = palette.shadow().interpolate(barBase, 0.30);

      if (settings.glow() && VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style())) {
        double glowPad = 2.0 + glowLevels[i] * 5.0;
        gc.setFill(barBase.deriveColor(0, 1.0, 1.0, settings.alpha() * (0.08 + glowLevels[i] * 0.12)));
        gc.fillRoundRect(
            barX - glowPad * 0.5,
            Math.max(regionTop, barY - glowPad),
            actualWidth + glowPad,
            Math.min(regionHeight, barHeight + glowPad * 1.5),
            actualWidth + glowPad,
            actualWidth + glowPad);
      }

      gc.setFill(new LinearGradient(
          0, barY, 0, regionBottom,
          false, CycleMethod.NO_CYCLE,
          new Stop(0.0, barTop.deriveColor(0, 1.0, 1.0, settings.alpha())),
          new Stop(0.55, barBase.deriveColor(0, 1.0, 1.0, settings.alpha() * 0.96)),
          new Stop(1.0, barBottom.deriveColor(0, 1.0, 1.0, settings.alpha() * 0.92))));
      gc.fillRoundRect(barX, barY, actualWidth, barHeight, 5.0, 5.0);

      if (VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style())) {
        double peakLevel = Math.max(level, peakLevels[i]);
        if (peakLevel > level + 0.015) {
          double peakY = regionBottom - Math.max(2.0, Math.pow(peakLevel, 0.70) * regionHeight);
          gc.setFill(palette.accent().interpolate(Color.WHITE, 0.20).deriveColor(0, 1.0, 1.0, settings.alpha() * 0.90));
          gc.fillRoundRect(barX, peakY, actualWidth, 3.0, 3.0, 3.0);
        }

        double traceX = barX + actualWidth * 0.5;
        double traceY = Math.max(regionTop, barY - Math.min(14.0, 3.0 + glowLevels[i] * 7.0));
        if (!traceStarted) {
          gc.moveTo(traceX, traceY);
          traceStarted = true;
        } else {
          gc.lineTo(traceX, traceY);
        }
      }
    }

    if (traceStarted && VnAudioVisualizerConfig.STYLE_DYNAMIC.equals(settings.style())) {
      gc.stroke();
    }
  }

  /**
   * Lets all bars sink by one step when there is no spectrum.
   *
   * @param factor share of its height that a bar keeps
   * @param hard whether peaks and glow disappear faster, because the visualizer is off or there is no audio
   */
  private void decay(double factor, boolean hard) {
    for (int i = 0; i < levels.length; i++) {
      levels[i] *= factor;
      if (levels[i] < 0.0001) levels[i] = 0.0;
      levelVelocities[i] *= hard ? 0.68 : 0.82;
      peakVelocities[i] += hard ? 0.006 : 0.010;
      peakLevels[i] = Math.max(levels[i], peakLevels[i] - peakVelocities[i] * (hard ? 0.065 : 0.045));
      if (peakLevels[i] < 0.0001) peakLevels[i] = 0.0;
      widthVelocities[i] *= hard ? 0.72 : 0.82;
      widthMultipliers[i] = Scalars.clampFinite(1.0 + (widthMultipliers[i] - 1.0) * factor, 0.62, 1.42);
      if (Math.abs(widthMultipliers[i] - 1.0) < 0.002) widthMultipliers[i] = 1.0;
      glowLevels[i] *= hard ? 0.80 : 0.88;
    }
    beatFlashIntensity *= hard ? 0.82 : 0.90;
  }

  /** Resets the bars that aren't shown, so that they start at zero when the number of bars increases. */
  private void clearInactiveBars(int activeBars) {
    for (int i = activeBars; i < levels.length; i++) {
      levels[i] = 0.0;
      targets[i] = 0.0;
      levelVelocities[i] = 0.0;
      peakLevels[i] = 0.0;
      peakVelocities[i] = 0.0;
      widthMultipliers[i] = 1.0;
      widthVelocities[i] = 0.0;
      glowLevels[i] = 0.0;
    }
  }

  /**
   * Spreads a spectrum evenly over the bars, with the bass on the left. High frequencies are lowered a little.
   *
   * @param magnitudes strength of each frequency band in decibels
   * @param out receives a height from 0 through 1 for each bar
   */
  private void mapSpectrumToTargets(float[] magnitudes, double[] out, int activeBars) {
    Arrays.fill(out, 0.0);
    if (magnitudes == null || magnitudes.length == 0 || out.length == 0 || activeBars <= 0) return;
    double bandsPerBar = magnitudes.length / (double) activeBars;

    for (int i = 0; i < activeBars; i++) {
      int start = (int) Math.floor(i * bandsPerBar);
      int end = (int) Math.ceil((i + 1) * bandsPerBar);
      if (end <= start) end = start + 1;
      start = Math.max(0, Math.min(start, magnitudes.length - 1));
      end = Math.max(start + 1, Math.min(end, magnitudes.length));

      double sum = 0.0;
      int count = 0;
      for (int j = start; j < end; j++) {
        sum += normalizeSpectrumLevel(magnitudes[j]);
        count++;
      }
      double avg = count == 0 ? 0.0 : (sum / count);
      double freqWeight = 1.0 - (i / (double) activeBars) * 0.35;
      out[i] = Scalars.clampFinite(avg * freqWeight, 0.0, 1.0);
    }
  }

  /**
   * Spreads the lower quarter of a spectrum over the bars, with the bass in the middle and higher frequencies
   * towards both sides.
   */
  private void mapTitleSpectrumToTargets(float[] magnitudes, int bars) {
    // Center the bass under the dock and give the lower bands more room.
    double highestBin = (magnitudes.length - 1) * .25;
    for (int i = 0; i < bars; i++) {
      double distance = Math.abs(2.0 * (i + .5) / bars - 1.0);
      double bin = distance * distance * highestBin;
      int lower = (int) bin;
      int upper = Math.min(lower + 1, magnitudes.length - 1);
      double fraction = bin - lower;
      double low = normalizeSpectrumLevel(magnitudes[lower]);
      double high = normalizeSpectrumLevel(magnitudes[upper]);
      targets[i] = low + fraction * (high - low);
    }
  }

  /** Converts decibels to a height from 0 through 1. -60 dB and less is 0, and 0 dB is 1. */
  private double normalizeSpectrumLevel(double db) {
    return Math.pow(Scalars.clampFinite((db + 60.0) / 60.0, 0.0, 1.0), 0.72);
  }

  /**
   * Look of the visualizer in one frame.
   *
   * @param enabled whether it is shown
   * @param bars number of bars
   * @param style {@link VnAudioVisualizerConfig#STYLE_DYNAMIC} or {@link VnAudioVisualizerConfig#STYLE_MINIMAL}
   * @param colorToken color as text, or {@code auto} or nothing for changing colors
   * @param accentToken color of the highlights as text, or {@code auto} or nothing to derive it
   * @param alpha opacity, 0 through 1
   * @param glow whether bars glow in the dynamic style
   * @param heightFactor greatest height as a fraction of the space above the text box
   * @param zIndex depth among the characters
   */
  record Settings(
      boolean enabled,
      int bars,
      String style,
      String colorToken,
      String accentToken,
      double alpha,
      boolean glow,
      double heightFactor,
      int zIndex) {
    /**
     * Reads the settings from the story's variables. Missing values are replaced by defaults and others limited
     * to their range.
     */
    static Settings from(VnState state) {
      String style = VnAudioVisualizerConfig.normalizeStyle(readStringVariable(state, VnAudioVisualizerConfig.VAR_STYLE));
      String colorToken = readStringVariable(state, VnAudioVisualizerConfig.VAR_COLOR);
      String accentToken = readStringVariable(state, VnAudioVisualizerConfig.VAR_ACCENT);
      Double alphaValue = readDoubleVariable(state, VnAudioVisualizerConfig.VAR_ALPHA);
      Double heightValue = readDoubleVariable(state, VnAudioVisualizerConfig.VAR_HEIGHT);
      Double zValue = readDoubleVariable(state, VnAudioVisualizerConfig.VAR_Z);
      Boolean glowValue = readBooleanVariable(state, VnAudioVisualizerConfig.VAR_GLOW);
      return new Settings(
          isEnabled(state),
          barCount(state),
          style,
          colorToken,
          accentToken,
          alphaValue == null ? VnAudioVisualizerConfig.DEFAULT_ALPHA : VnAudioVisualizerConfig.clampAlpha(alphaValue),
          glowValue == null || glowValue,
          heightValue == null ? VnAudioVisualizerConfig.DEFAULT_HEIGHT : VnAudioVisualizerConfig.clampHeight(heightValue),
          zValue == null ? VnAudioVisualizerConfig.DEFAULT_Z : (int) Math.round(zValue));
    }

    /** Returns whether the story has turned the visualizer on. It is off by default. */
    private static boolean isEnabled(VnState state) {
      return state != null && VnAudioVisualizerConfig.isTruthy(state.getVariables().get(VnAudioVisualizerConfig.VAR_ENABLED));
    }

    /** Returns how many bars the story asks for, within the allowed range. */
    private static int barCount(VnState state) {
      Double override = readDoubleVariable(state, VnAudioVisualizerConfig.VAR_BARS);
      if (override == null) return VnAudioVisualizerConfig.DEFAULT_BARS;
      return VnAudioVisualizerConfig.clampBars((int) Math.round(override));
    }
  }

  /**
   * Colors of one frame.
   *
   * @param base main color of the bars
   * @param accent color of highlights
   * @param shadow color at the foot of the bars
   */
  private record Palette(Color base, Color accent, Color shadow) {}
}
