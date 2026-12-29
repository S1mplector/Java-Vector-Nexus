package com.jvn.core.vn;

/**
 * One line of the story: a text, who says it, and optionally a character to show and a voice recording to play
 * with it.
 *
 * <p>The name above the text and the character on the stage are independent of each other. A line can name a
 * speaker who isn't shown, or show a character without naming one. Instances don't change.
 */
public class DialogueLine {
  private final String speakerName;
  private final String speakerId;
  private final String speakerColor;
  private final String text;
  private final String characterId;
  private final String expression;
  private final CharacterPosition position;
  private final String voiceTrackId;

  private DialogueLine(Builder builder) {
    this.speakerName = builder.speakerName;
    this.speakerId = builder.speakerId;
    this.speakerColor = builder.speakerColor;
    this.text = builder.text;
    this.characterId = builder.characterId;
    this.expression = builder.expression;
    this.position = builder.position;
    this.voiceTrackId = builder.voiceTrackId;
  }

  /** Returns the name shown above the text, before variables are filled in; empty for narration. */
  public String getSpeakerName() { return speakerName; }
  /**
   * Returns the id of the character who speaks, or {@code null} if it isn't known. Unlike
   * {@link #getCharacterId}, it doesn't make the character appear.
   */
  public String getSpeakerId() { return speakerId; }
  /**
   * Returns the color of the name, such as {@code #FF8800}, or {@code null} for the default of the dialogue
   * box.
   */
  public String getSpeakerColor() { return speakerColor; }
  /** Returns the text as written in the script, with its style tags and before translation and variables. */
  public String getText() { return text; }
  /** Returns the character that appears with the line, or {@code null} if the stage stays as it is. */
  public String getCharacterId() { return characterId; }
  /**
   * Returns the expression of the shown character. It only matters if {@link #getCharacterId} isn't
   * {@code null}.
   */
  public String getExpression() { return expression; }
  /** Returns where the character appears. It only matters if {@link #getCharacterId} isn't {@code null}. */
  public CharacterPosition getPosition() { return position; }
  /**
   * Returns the voice recording that starts with the line, or {@code null}. It replaces one that is still
   * playing.
   */
  public String getVoiceTrackId() { return voiceTrackId; }

  /**
   * Starts a line without speaker or text. Its character, if one is set, is shown {@code neutral} in the
   * center.
   */
  public static Builder builder() { return new Builder(); }

  /** Collects the settings of a line. All of them are optional; without a speaker name, the line is narration. */
  public static class Builder {
    private String speakerName = "";
    private String speakerId = null;
    private String speakerColor = null;
    private String text = "";
    private String characterId = null;
    private String expression = "neutral";
    private CharacterPosition position = CharacterPosition.CENTER;
    private String voiceTrackId = null;

    /** Sets the name shown above the text. Empty means narration. */
    public Builder speakerName(String name) { this.speakerName = name; return this; }
    /** Sets the id of the character who speaks, without showing them. */
    public Builder speakerId(String id) { this.speakerId = id; return this; }
    /** Sets the color of the name as a color text, or {@code null} for the default. */
    public Builder speakerColor(String color) { this.speakerColor = color; return this; }
    public Builder text(String text) { this.text = text; return this; }
    /** Sets the character to show with the line, or {@code null} to leave the stage as it is. */
    public Builder characterId(String id) { this.characterId = id; return this; }
    /** Sets the expression of the shown character. The default is {@code neutral}. */
    public Builder expression(String expression) { this.expression = expression; return this; }
    /** Sets where the character is shown. The default is the center. */
    public Builder position(CharacterPosition position) { this.position = position; return this; }
    /** Sets the voice recording to play, or {@code null} for none. */
    public Builder voiceTrackId(String voiceTrackId) { this.voiceTrackId = voiceTrackId; return this; }
    public DialogueLine build() { return new DialogueLine(this); }
  }
}
