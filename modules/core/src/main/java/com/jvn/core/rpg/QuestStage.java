package com.jvn.core.rpg;

import java.io.Serializable;

/** One step of a {@link Quest}. */
public class QuestStage implements Serializable {
  private String id;
  private String description;
  private boolean completed;

  /** Creates a stage without an id or description. */
  public QuestStage() {}
  /** Creates a stage that isn't completed. */
  public QuestStage(String id, String description) { this.id = id; this.description = description; }

  /** Returns the id. */
  public String getId() { return id; }
  /** Sets the id. */
  public void setId(String id) { this.id = id; }
  /** Returns the description shown to the player. */
  public String getDescription() { return description; }
  /** Sets the description shown to the player. */
  public void setDescription(String description) { this.description = description; }
  /** Returns whether the stage is completed. */
  public boolean isCompleted() { return completed; }
  /** Sets whether the stage is completed. */
  public void setCompleted(boolean completed) { this.completed = completed; }
}
