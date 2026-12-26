package com.jvn.core.vn.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Parses inline markup in dialogue text and converts to TextSpan list.
 * 
 * Markup format:
 * - {shake}text{/shake} - Shaking text
 * - {wave}text{/wave} - Wave effect
 * - {bounce}text{/bounce} - Bouncing text
 * - {color=#FF0000}text{/color} - Colored text
 * - {speed=0.5}text{/speed} - Slower text (0.5x)
 * - {speed=2.0}text{/speed} - Faster text (2x)
 * - {delay=500} - 500ms pause
 * - {w} / {w=1.0} - Pause text reveal until input, or for a timed number of seconds
 * - {nw} / {nw=1.0} - Auto-advance without waiting, optionally after a timed number of seconds
 * - {b}text{/b} - Bold
 * - {i}text{/i} - Italic
 * - {rainbow}text{/rainbow} - Rainbow colors
 * - {ruby=Furigana}Base{/ruby} - Ruby text (Furigana) above the base text
 * 
 * Effects can be nested: {shake}{color=#FF0000}scary{/color}{/shake}
 */
public class TextParser {

  // Pattern to match tags like {shake}, {/shake}, {color=#FF0000}, {delay=500}
  private static final Pattern TAG_PATTERN = Pattern.compile("\\{(/?)([a-zA-Z]+)(?:=([^}]+))?\\}");

  /** What a control tag does: pause the text, or go on without waiting for the player. */
  public enum ControlTagType {
    WAIT,
    NOWAIT
  }

  /**
   * A control tag in a text.
   *
   * @param position number of visible characters before it
   * @param durationMs pause in milliseconds, or {@code null} if the tag names none
   */
  public record ControlTag(ControlTagType type, int position, @Nullable Long durationMs) {}

  /**
   * Parse text with inline markup into a list of TextSpans
   */
  public static List<TextSpan> parse(String text) {
    if (text == null || text.isEmpty()) {
      return List.of(new TextSpan(""));
    }

    List<TextSpan> spans = new ArrayList<>();
    
    // Track current state
    TextEffect currentEffect = TextEffect.NONE;
    String currentColor = null;
    float currentSpeed = 1.0f;
    int pendingDelay = 0;
    String currentRubyText = null;

    Matcher matcher = TAG_PATTERN.matcher(text);
    int lastEnd = 0;

    while (matcher.find()) {
      // Add text before this tag
      if (matcher.start() > lastEnd) {
        String segment = text.substring(lastEnd, matcher.start());
        if (!segment.isEmpty()) {
          spans.add(new TextSpan(segment, currentEffect, currentColor, currentSpeed, pendingDelay, currentRubyText));
          pendingDelay = 0; // Clear delay after use
        }
      }

      String isClosing = matcher.group(1);
      String tagName = matcher.group(2).toLowerCase(Locale.ROOT);
      String tagValue = matcher.group(3);

      if (isClosing.isEmpty()) {
        // Opening tag
        switch (tagName) {
          case "shake" -> currentEffect = TextEffect.SHAKE;
          case "wave" -> currentEffect = TextEffect.WAVE;
          case "bounce" -> currentEffect = TextEffect.BOUNCE;
          case "rainbow" -> currentEffect = TextEffect.RAINBOW;
          case "b", "bold" -> currentEffect = TextEffect.BOLD;
          case "i", "italic" -> currentEffect = TextEffect.ITALIC;
          case "color" -> {
            if (tagValue != null) currentColor = tagValue;
          }
          case "speed" -> {
            if (tagValue != null) {
              currentSpeed = parseSpeed(tagValue, currentSpeed);
            }
          }
          case "delay" -> {
            if (tagValue != null) {
              pendingDelay = parseDelay(tagValue, pendingDelay);
            }
          }
          case "ruby" -> {
            if (tagValue != null) currentRubyText = tagValue;
          }
        }
      } else {
        // Closing tag
        switch (tagName) {
          case "shake", "wave", "bounce", "rainbow", "b", "bold", "i", "italic" -> currentEffect = TextEffect.NONE;
          case "color" -> currentColor = null;
          case "speed" -> currentSpeed = 1.0f;
          case "ruby" -> currentRubyText = null;
        }
      }

      lastEnd = matcher.end();
    }

    // Add remaining text
    if (lastEnd < text.length()) {
      String segment = text.substring(lastEnd);
      if (!segment.isEmpty()) {
        spans.add(new TextSpan(segment, currentEffect, currentColor, currentSpeed, pendingDelay, currentRubyText));
      }
    }

    // Ensure at least one span
    if (spans.isEmpty()) {
      spans.add(new TextSpan(""));
    }

    return spans;
  }

  /**
   * Get plain text without markup tags
   */
  public static String stripTags(String text) {
    if (text == null) return "";
    return TAG_PATTERN.matcher(text).replaceAll("");
  }

  /**
   * Calculate total character count excluding markup
   */
  public static int plainLength(String text) {
    if (text == null) return 0;
    Matcher matcher = TAG_PATTERN.matcher(text);
    int length = 0;
    int lastEnd = 0;
    while (matcher.find()) {
      length += matcher.start() - lastEnd;
      lastEnd = matcher.end();
    }
    length += text.length() - lastEnd;
    return length;
  }

  /**
   * Extract Ren'Py-style text control tags, positioned in visible-character space.
   * Numeric tag values use Ren'Py semantics and are interpreted as seconds.
   * Suffixes "ms" and "s" are also accepted for convenience.
   */
  public static List<ControlTag> controlTags(String text) {
    if (text == null || text.isEmpty()) {
      return List.of();
    }

    List<ControlTag> controls = new ArrayList<>();
    Matcher matcher = TAG_PATTERN.matcher(text);
    int plainIndex = 0;
    int lastEnd = 0;

    while (matcher.find()) {
      if (matcher.start() > lastEnd) {
        plainIndex += text.substring(lastEnd, matcher.start()).length();
      }

      String isClosing = matcher.group(1);
      if (isClosing.isEmpty()) {
        String tagName = matcher.group(2).toLowerCase(Locale.ROOT);
        String tagValue = matcher.group(3);
        ControlTagType type = switch (tagName) {
          case "w", "wait" -> ControlTagType.WAIT;
          case "nw", "nowait" -> ControlTagType.NOWAIT;
          default -> null;
        };
        if (type != null) {
          controls.add(new ControlTag(type, plainIndex, parseControlDurationMs(tagValue)));
        }
      }

      lastEnd = matcher.end();
    }

    return controls;
  }

  private static @Nullable Long parseControlDurationMs(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }

    String value = raw.trim().toLowerCase(Locale.ROOT);
    double multiplier = 1000.0;
    if (value.endsWith("ms")) {
      multiplier = 1.0;
      value = value.substring(0, value.length() - 2).trim();
    } else if (value.endsWith("s")) {
      value = value.substring(0, value.length() - 1).trim();
    }

    try {
      double parsed = Double.parseDouble(value);
      if (!Double.isFinite(parsed)) return null;
      return Math.max(0L, Math.round(parsed * multiplier));
    } catch (NumberFormatException ignored) {
      return null;
    }
  }

  /** Keeps the current speed when the value is not a number above zero. */
  private static float parseSpeed(String raw, float current) {
    try {
      float speed = Float.parseFloat(raw.trim());
      return Float.isFinite(speed) && speed > 0 ? speed : current;
    } catch (NumberFormatException e) {
      return current;
    }
  }

  /** Keeps the current delay when the value is not a whole number of milliseconds from zero. */
  private static int parseDelay(String raw, int current) {
    try {
      int delayMs = Integer.parseInt(raw.trim());
      return delayMs >= 0 ? delayMs : current;
    } catch (NumberFormatException e) {
      return current;
    }
  }

  /** How the {@code {speed}} and {@code {delay}} tags of a text change when each visible character appears. */
  public static RevealTiming revealTiming(String text) {
    float[] speeds = new float[plainLength(text)];
    int[] delays = new int[speeds.length];
    int position = 0;
    for (TextSpan span : parse(text)) {
      if (span.length() == 0) continue;
      delays[position] = span.getDelayMs();
      Arrays.fill(speeds, position, position + span.length(), span.getSpeedMultiplier());
      position += span.length();
    }
    return new RevealTiming(speeds, delays);
  }

  /** The time between the visible characters of a text. */
  public static final class RevealTiming {
    private final float[] speeds;
    private final int[] delays;

    private RevealTiming(float[] speeds, int[] delays) {
      this.speeds = speeds;
      this.delays = delays;
    }

    /**
     * @param position index of a visible character
     * @param msPerCharacter the player's text speed; 0 shows text at once, apart from delays
     * @return milliseconds from the previous character to this one
     */
    public double millisBefore(int position, long msPerCharacter) {
      double normal = Math.max(0, msPerCharacter);
      if (position < 0 || position >= speeds.length) return normal;
      return normal / speeds[position] + delays[position];
    }
  }
}
