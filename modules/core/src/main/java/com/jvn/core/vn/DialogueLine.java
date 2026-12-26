package com.jvn.core.vn;

/**
 * Represents a single line of dialogue in a visual novel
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

  public String getSpeakerName() { return speakerName; }
  public String getSpeakerId() { return speakerId; }
  public String getSpeakerColor() { return speakerColor; }
  public String getText() { return text; }
  public String getCharacterId() { return characterId; }
  public String getExpression() { return expression; }
  public CharacterPosition getPosition() { return position; }
  public String getVoiceTrackId() { return voiceTrackId; }

  public static Builder builder() { return new Builder(); }

  /** Collects the settings of a line. Without a speaker name, it is narration. */
  public static class Builder {
    private String speakerName = "";
    private String speakerId = null;
    private String speakerColor = null;
    private String text = "";
    private String characterId = null;
    private String expression = "neutral";
    private CharacterPosition position = CharacterPosition.CENTER;
    private String voiceTrackId = null;

    public Builder speakerName(String name) { this.speakerName = name; return this; }
    public Builder speakerId(String id) { this.speakerId = id; return this; }
    public Builder speakerColor(String color) { this.speakerColor = color; return this; }
    public Builder text(String text) { this.text = text; return this; }
    public Builder characterId(String id) { this.characterId = id; return this; }
    public Builder expression(String expression) { this.expression = expression; return this; }
    public Builder position(CharacterPosition position) { this.position = position; return this; }
    public Builder voiceTrackId(String voiceTrackId) { this.voiceTrackId = voiceTrackId; return this; }
    public DialogueLine build() { return new DialogueLine(this); }
  }
}
