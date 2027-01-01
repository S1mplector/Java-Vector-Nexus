package com.jvn.core.vn.save;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.VnAudioCommand;
import com.jvn.core.vn.VnExternalCommand;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnTransition;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import org.jspecify.annotations.Nullable;

/**
 * A short description of every step of a script, by which a later version of the script can be compared with it.
 *
 * <p>Saves refer to steps by their index, and indexes change as soon as somebody adds or removes a line. Each save
 * therefore also holds the outline of the script it was made with. {@link ScriptRelocation} compares it with the outline
 * of the script that is running when the save is loaded.
 *
 * <p>A step is described by one number: its type in the upper {@value #TYPE_BITS} bits and a checksum of its content
 * below. The content is only what makes the step recognizable, such as the text of a line. Voice recordings, expressions,
 * positions, durations and source lines are left out, so that changing them, or adding voices to a finished game, doesn't
 * make a line look like a new one. An outline takes about five and a half characters for each step in a save file.
 *
 * <p>The numbers are part of the save format. Changing how they are calculated makes all steps of older saves look
 * edited, which {@link ScriptRelocation} only partly makes up for. Outlines don't change and can be used by any thread.
 */
final class ScriptOutline {
  private static final int TYPE_BITS = 5;
  private static final int CONTENT_BITS = Integer.SIZE - TYPE_BITS;
  /** The source line inside the payload of inline Java, which changes whenever a line is added above. */
  private static final Pattern JAVA_LINE = Pattern.compile("\u00a7LINE\u00a7\\d+\n");

  private final int[] steps;

  private ScriptOutline(int[] steps) {
    this.steps = steps;
  }

  /** Describes all steps of a script, in time proportional to the length of their texts. */
  static ScriptOutline of(VnScenario scenario) {
    List<VnNode> nodes = scenario.getNodes();
    int[] steps = new int[nodes.size()];
    for (int i = 0; i < steps.length; i++) steps[i] = describe(nodes.get(i));
    return new ScriptOutline(steps);
  }

  /**
   * Reads an outline from a save.
   *
   * @param encoded text made by {@link #encode}
   * @return the outline, or {@code null} if the text is missing, empty or damaged
   */
  static @Nullable ScriptOutline decode(@Nullable String encoded) {
    if (encoded == null || encoded.isBlank()) return null;
    byte[] bytes;
    try {
      bytes = Base64.getDecoder().decode(encoded);
    } catch (IllegalArgumentException damaged) {
      // The save can still be used with its indexes, so this is no reason to refuse it.
      return null;
    }
    if (bytes.length % Integer.BYTES != 0) return null;
    int[] steps = new int[bytes.length / Integer.BYTES];
    ByteBuffer.wrap(bytes).asIntBuffer().get(steps);
    return new ScriptOutline(steps);
  }

  /** Returns the outline as Base64 text for a save. It is empty for a script without steps. */
  String encode() {
    ByteBuffer bytes = ByteBuffer.allocate(steps.length * Integer.BYTES);
    bytes.asIntBuffer().put(steps);
    return Base64.getEncoder().encodeToString(bytes.array());
  }

  /** Returns the number of steps. */
  int size() {
    return steps.length;
  }

  /** Returns the number that describes a step. Equal steps have equal numbers; different ones almost never do. */
  int step(int index) {
    return steps[index];
  }

  /** Returns whether two steps, given by their numbers, have the same type. */
  static boolean sameType(int step, int other) {
    return step >>> CONTENT_BITS == other >>> CONTENT_BITS;
  }

  /** Returns whether the number describes a line or a choice, where players stop and can save. */
  static boolean isInteractive(int step) {
    int type = step >>> CONTENT_BITS;
    return type == VnNodeType.DIALOGUE.ordinal() || type == VnNodeType.CHOICE.ordinal();
  }

  /** Two outlines are equal if all their steps are, which means that indexes of one script are valid in the other. */
  @Override
  public boolean equals(Object other) {
    return other instanceof ScriptOutline outline && Arrays.equals(steps, outline.steps);
  }

  @Override
  public int hashCode() {
    return Arrays.hashCode(steps);
  }

  private static int describe(VnNode node) {
    CRC32 checksum = new CRC32();
    checksum.update(content(node).getBytes(StandardCharsets.UTF_8));
    return node.getType().ordinal() << CONTENT_BITS | (int) checksum.getValue() >>> TYPE_BITS;
  }

  /** Returns what makes a step recognizable among others of its type. Empty if there is nothing worth comparing. */
  private static String content(VnNode node) {
    return switch (node.getType()) {
      // The speaker is left out, so that renaming a character doesn't change all of their lines.
      case DIALOGUE -> node.getDialogue() == null ? "" : join(node.getDialogue().getText());
      case CHOICE -> join(node.getChoices().stream().map(Choice::getText).toArray(String[]::new));
      case BACKGROUND -> join(node.getBackgroundId());
      case TRANSITION -> {
        VnTransition transition = node.getTransition();
        yield transition == null ? "" : join(transition.getType().name(), transition.getTargetBackgroundId());
      }
      case SHOW, MOVE -> join(node.getCharacterToShow(), node.getDisplaySlot());
      case HIDE -> join(node.getCharacterToHide(), node.getDisplaySlot());
      case GROUP -> join(node.getGroupTargetId(), node.getGroupParentId());
      case JUMP, CALL -> join(node.getJumpLabel());
      case AUDIO -> {
        VnAudioCommand audio = node.getAudioCommand();
        yield audio == null ? "" : join(audio.getType().name(), audio.getTrackId());
      }
      case EXTERNAL -> {
        VnExternalCommand command = node.getExternalCommand();
        yield command == null ? "" : join(command.getProvider(), withoutSourceLine(command.getPayload()));
      }
      case RETURN, WAIT, PARTICLE, END -> "";
    };
  }

  private static @Nullable String withoutSourceLine(@Nullable String payload) {
    return payload == null ? null : JAVA_LINE.matcher(payload).replaceFirst("");
  }

  /** Joins values so that different lists give different texts. {@code null} counts as empty. */
  private static String join(@Nullable String... values) {
    StringBuilder joined = new StringBuilder();
    for (String value : values) joined.append(value == null ? "" : value).append('\0');
    return joined.toString();
  }
}
