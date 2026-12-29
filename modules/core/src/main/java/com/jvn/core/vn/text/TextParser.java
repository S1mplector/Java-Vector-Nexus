package com.jvn.core.vn.text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Reads the tags in dialogue text, such as {@code {shake}}, and splits the text into pieces of the same style.
 *
 * <p>Tags are written as {@code {name}}, {@code {name=value}} and {@code {/name}}; case doesn't matter:
 * <ul>
 * <li>{@code {shake}}, {@code {wave}}, {@code {bounce}}, {@code {rainbow}}: animated text
 * <li>{@code {b}}, {@code {bold}}, {@code {i}}, {@code {italic}}: font style
 * <li>{@code {color=#FF0000}}: text color
 * <li>{@code {speed=0.5}}: speed at which the text appears; 0.5 is half as fast
 * <li>{@code {delay=500}}: pause in milliseconds before the text that follows
 * <li>{@code {ruby=Furigana}}: small text above the text that follows
 * <li>{@code {w}}, {@code {w=1.0}}: waits for the player or for a number of seconds
 * <li>{@code {nw}}, {@code {nw=1.0}}: goes on without waiting, at once or after a number of seconds
 * </ul>
 *
 * <p>Color, speed, ruby text and one effect can be combined. The effects of the first two groups replace each
 * other: a second one takes the place of the first, and any closing tag among them ends the effect. Everything
 * that looks like a tag is removed from the text, even if its name is unknown.
 *
 * <p>Positions and lengths count {@code char} values of the text without tags. All methods are stateless.
 */
public class TextParser {

  // Pattern to match tags like {shake}, {/shake}, {color=#FF0000}, {delay=500}
  /**
   * A tag: an optional slash, a name of letters, and an optional value after an equals sign. The groups hold
   * these three parts.
   */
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
   * Splits a text into pieces of the same style. Tags with a value that can't be read are ignored.
   *
   * @param text text with tags; {@code null} counts as empty
   * @return the pieces in their order, at least one; its text is empty if nothing is visible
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

  /** Returns the text without its tags, or an empty text for {@code null}. */
  public static String stripTags(String text) {
    if (text == null) return "";
    return TAG_PATTERN.matcher(text).replaceAll("");
  }

  /** Returns the length of the text without its tags, or 0 for {@code null}. */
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
   * Returns the tags that pause the text or let it go on by itself, in their order.
   *
   * <p>Their values are seconds, and may also be written with {@code s} or {@code ms} at the end. A value that
   * can't be read counts as missing, and a negative one as 0.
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

  /**
   * Reads the duration of a control tag in milliseconds. Returns {@code null} if there is none or it can't be
   * read.
   *
   * @param raw seconds, or a number ending in {@code s} or {@code ms}
   */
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

  /**
   * Returns how the {@code {speed}} and {@code {delay}} tags of a text change when each visible character
   * appears. A delay applies to the first character after it.
   */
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

    /** Keeps both arrays without copying them. They have one value for each visible character. */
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
