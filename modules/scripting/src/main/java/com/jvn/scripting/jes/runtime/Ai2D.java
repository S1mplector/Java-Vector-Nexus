package com.jvn.scripting.jes.runtime;

/**
 * Settings and working state of the {@code Ai2D} component, which moves an entity and lets it attack. {@link
 * JesScene2D} runs the behavior. Distances are in world units and times in milliseconds.
 *
 * <p>The types it knows are {@code chase} (also {@code chasehero} and {@code chase_and_attack}), {@code
 * patrol}, {@code patrol_chase}, {@code guard} and any name containing {@code flee}. Case doesn't matter, and
 * an entity with another type stands still.
 */
public class Ai2D {
  private String type;
  private String target;
  private double aggroRange;
  private double attackRange;
  private double attackIntervalMs;
  private double attackAmount;
  private double moveSpeed;
  private double attackCooldownMs;
  private double patrolRadius;
  private double patrolIntervalMs = 1500.0;
  private double patrolGoalX;
  private double patrolGoalY;
  private boolean hasPatrolGoal;
  private double patrolElapsedMs;
  private boolean requiresLineOfSight;
  private double guardRadius;
  private double fleeDistance;
  private double lastDirX;
  private double lastDirY;

  /** Returns the name of the behavior; see the class description for the known names. */
  public String getType() { return type; }
  /** Sets the name of the behavior. An unknown name makes the entity stand still. */
  public void setType(String type) { this.type = type; }

  /** Returns the name of the entity to pursue. When it is blank, the player is used. */
  public String getTarget() { return target; }
  /** Sets the name of the entity to pursue; blank for the player. */
  public void setTarget(String target) { this.target = target; }

  /**
   * Returns the distance within which the target is noticed. Zero or less means any distance when chasing,
   * and never when patrolling.
   */
  public double getAggroRange() { return aggroRange; }
  /**
   * Sets the distance within which the target is noticed.
   *
   * @see #getAggroRange()
   */
  public void setAggroRange(double aggroRange) { this.aggroRange = aggroRange; }

  /**
   * Returns the distance at which the entity stops and attacks. Zero or less means the width of one grid
   * tile.
   */
  public double getAttackRange() { return attackRange; }
  /**
   * Sets the distance at which the entity stops and attacks.
   *
   * @see #getAttackRange()
   */
  public void setAttackRange(double attackRange) { this.attackRange = attackRange; }

  /** Returns the time between attacks. Zero or less means one second. */
  public double getAttackIntervalMs() { return attackIntervalMs; }
  /** Sets the time between attacks; zero or less for one second. */
  public void setAttackIntervalMs(double attackIntervalMs) { this.attackIntervalMs = attackIntervalMs; }

  /**
   * Returns the damage of one attack. Zero or less means the attack value of the entity's own {@link Stats}.
   */
  public double getAttackAmount() { return attackAmount; }
  /** Sets the damage of one attack; zero or less to use the entity's own {@link Stats}. */
  public void setAttackAmount(double attackAmount) { this.attackAmount = attackAmount; }

  /**
   * Returns the speed in world units per second. Zero or less means the speed of the entity's own {@link
   * Stats} or, without one, a built-in default.
   */
  public double getMoveSpeed() { return moveSpeed; }
  /**
   * Sets the speed in world units per second.
   *
   * @see #getMoveSpeed()
   */
  public void setMoveSpeed(double moveSpeed) { this.moveSpeed = moveSpeed; }

  /** Returns the time left until the next attack is possible. The scene counts it down. */
  public double getAttackCooldownMs() { return attackCooldownMs; }
  /** Sets the time left until the next attack is possible. */
  public void setAttackCooldownMs(double attackCooldownMs) { this.attackCooldownMs = attackCooldownMs; }

  /**
   * Returns how far from the entity's spawn point its patrol goals are. Zero or less means three times the
   * shorter side of a grid tile.
   */
  public double getPatrolRadius() { return patrolRadius; }
  /**
   * Sets how far from the entity's spawn point its patrol goals are.
   *
   * @see #getPatrolRadius()
   */
  public void setPatrolRadius(double patrolRadius) { this.patrolRadius = patrolRadius; }

  /** Returns the time after which a new patrol goal is chosen, even if the current one wasn't reached. */
  public double getPatrolIntervalMs() { return patrolIntervalMs; }
  /** Sets the time after which a new patrol goal is chosen. */
  public void setPatrolIntervalMs(double patrolIntervalMs) { this.patrolIntervalMs = patrolIntervalMs; }

  /** Sets the point the entity is currently walking to, in world coordinates. The scene chooses it. */
  public void setPatrolGoal(double x, double y) { this.patrolGoalX = x; this.patrolGoalY = y; this.hasPatrolGoal = true; }
  /** Drops the current patrol goal, so that the scene chooses a new one. */
  public void clearPatrolGoal() { this.hasPatrolGoal = false; }
  /** Returns whether the entity is walking to a patrol goal. */
  public boolean hasPatrolGoal() { return hasPatrolGoal; }
  /** Returns the goal's x position. It is only meaningful while {@link #hasPatrolGoal()} is true. */
  public double getPatrolGoalX() { return patrolGoalX; }
  /** Returns the goal's y position. It is only meaningful while {@link #hasPatrolGoal()} is true. */
  public double getPatrolGoalY() { return patrolGoalY; }
  /** Returns the time since the current patrol goal was chosen. */
  public double getPatrolElapsed() { return patrolElapsedMs; }
  /** Sets the time since the current patrol goal was chosen, in milliseconds. */
  public void setPatrolElapsed(double ms) { this.patrolElapsedMs = ms; }

  /**
   * Returns whether the entity chases and attacks only while no collision tile is between it and its target.
   */
  public boolean isRequiresLineOfSight() { return requiresLineOfSight; }
  /** Sets whether collision tiles between the entity and its target stop it from chasing and attacking. */
  public void setRequiresLineOfSight(boolean requiresLineOfSight) { this.requiresLineOfSight = requiresLineOfSight; }

  /**
   * Returns how far the entity may go from its starting position before it turns back when the target is also
   * that far away. Zero or less means no limit.
   */
  public double getGuardRadius() { return guardRadius; }
  /**
   * Sets how far the entity may go from its starting position; zero or less for no limit.
   *
   * @see #getGuardRadius()
   */
  public void setGuardRadius(double guardRadius) { this.guardRadius = guardRadius; }

  /**
   * Returns the distance within which the entity moves away from its target instead of attacking. Zero or
   * less means that it never flees.
   */
  public double getFleeDistance() { return fleeDistance; }
  /** Sets the distance within which the entity moves away from its target; zero or less to never flee. */
  public void setFleeDistance(double fleeDistance) { this.fleeDistance = fleeDistance; }

  /** Returns the horizontal part of the last direction of movement. */
  public double getLastDirX() { return lastDirX; }
  /** Returns the vertical part of the last direction of movement. */
  public double getLastDirY() { return lastDirY; }
  /** Remembers the last direction of movement, which the scene uses to smooth turns. */
  public void setLastDir(double x, double y) { this.lastDirX = x; this.lastDirY = y; }
}
