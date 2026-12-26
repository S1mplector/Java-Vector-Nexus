package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A quest whose stages are completed in order. */
public class Quest implements Serializable {
  private String id;
  private String title;
  private final List<QuestStage> stages = new ArrayList<>();
  private int currentStage = 0;
  private boolean completed;

  /** Creates a quest without an id or title. */
  public Quest() {}
  /** Creates a quest without stages. */
  public Quest(String id, String title) { this.id = id; this.title = title; }

  /** Returns the id. */
  public String getId() { return id; }
  /** Sets the id. */
  public void setId(String id) { this.id = id; }
  /** Returns the title shown to the player. */
  public String getTitle() { return title; }
  /** Sets the title shown to the player. */
  public void setTitle(String title) { this.title = title; }

  /** Returns the live list of stages in their order. */
  public List<QuestStage> getStages() { return stages; }
  /** Adds a stage at the end. {@code null} is ignored. */
  public void addStage(QuestStage stage) { if (stage != null) stages.add(stage); }

  /** Returns the active stage, or {@code null} if there are no stages left. */
  public QuestStage getCurrentStage() {
    if (currentStage < 0 || currentStage >= stages.size()) return null;
    return stages.get(currentStage);
  }

  /**
   * Moves on to the next stage. After the last one, the quest is completed. This doesn't mark the {@link
   * QuestStage} itself as completed.
   */
  public void advance() {
    if (currentStage < stages.size()) currentStage++;
    if (currentStage >= stages.size()) completed = true;
  }

  /** Returns whether the whole quest is completed. */
  public boolean isCompleted() { return completed; }
  /** Sets whether the whole quest is completed. The stages aren't changed. */
  public void setCompleted(boolean completed) { this.completed = completed; }
}
