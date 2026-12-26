package com.jvn.core.rpg;

import java.io.Serializable;

/** A participant in turn-based combat, with its stats and turn meter. */
public class Combatant implements Serializable {
  private String id;
  private RpgStats stats = new RpgStats();
  private double atb;
  private int team; // 0 player, 1 enemy, etc.
  private boolean actedThisRound;

  /** Creates a combatant without an id, with new stats and an empty turn meter. */
  public Combatant() {}
  /**
   * Creates a combatant.
   *
   * @param stats its stats; {@code null} means new, empty ones
   * @param team team number; by convention 0 is the player's and 1 the enemies'
   */
  public Combatant(String id, RpgStats stats, int team) {
    this.id = id;
    if (stats != null) this.stats = stats;
    this.team = team;
  }

  /** Returns the id, or {@code null} if none was set. */
  public String getId() { return id; }
  /** Sets the id. */
  public void setId(String id) { this.id = id; }
  /** Returns the stats. They can be changed. */
  public RpgStats getStats() { return stats; }
  /** Replaces the stats. {@code null} is ignored. */
  public void setStats(RpgStats stats) { if (stats != null) this.stats = stats; }
  /** Returns how full the turn meter is. */
  public double getAtb() { return atb; }
  /** Sets how full the turn meter is. */
  public void setAtb(double atb) { this.atb = atb; }
  /** Returns the number of the team, such as 0 for the player and 1 for enemies. */
  public int getTeam() { return team; }
  /** Sets the number of the team. */
  public void setTeam(int team) { this.team = team; }
  /** Returns whether the combatant already had its turn in this round. */
  public boolean hasActedThisRound() { return actedThisRound; }
  /** Sets whether the combatant already had its turn in this round. */
  public void setActedThisRound(boolean actedThisRound) { this.actedThisRound = actedThisRound; }
  /** Returns the speed including its bonus. */
  public double getSpeed() { return stats == null ? 0 : stats.getSpeed(); }
}
