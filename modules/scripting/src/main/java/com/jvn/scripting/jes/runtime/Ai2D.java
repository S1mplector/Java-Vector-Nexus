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

  public String getType() { return type; }
  public void setType(String type) { this.type = type; }

  /** Returns the name of the entity to pursue. When it is blank, the player is used. */
  public String getTarget() { return target; }
  public void setTarget(String target) { this.target = target; }

  /**
   * Returns the distance within which the target is noticed. Zero or less means any distance when chasing,
   * and never when patrolling.
   */
  public double getAggroRange() { return aggroRange; }
  public void setAggroRange(double aggroRange) { this.aggroRange = aggroRange; }

  /**
   * Returns the distance at which the entity stops and attacks. Zero or less means the width of one grid
   * tile.
   */
  public double getAttackRange() { return attackRange; }
  public void setAttackRange(double attackRange) { this.attackRange = attackRange; }

  /** Returns the time between attacks. Zero or less means one second. */
  public double getAttackIntervalMs() { return attackIntervalMs; }
  public void setAttackIntervalMs(double attackIntervalMs) { this.attackIntervalMs = attackIntervalMs; }

  /**
   * Returns the damage of one attack. Zero or less means the attack value of the entity's own {@link Stats}.
   */
  public double getAttackAmount() { return attackAmount; }
  public void setAttackAmount(double attackAmount) { this.attackAmount = attackAmount; }

  /**
   * Returns the speed in world units per second. Zero or less means the speed of the entity's own {@link
   * Stats} or, without one, a built-in default.
   */
  public double getMoveSpeed() { return moveSpeed; }
  public void setMoveSpeed(double moveSpeed) { this.moveSpeed = moveSpeed; }

  /** Returns the time left until the next attack is possible. The scene counts it down. */
  public double getAttackCooldownMs() { return attackCooldownMs; }
  public void setAttackCooldownMs(double attackCooldownMs) { this.attackCooldownMs = attackCooldownMs; }

  public double getPatrolRadius() { return patrolRadius; }
  public void setPatrolRadius(double patrolRadius) { this.patrolRadius = patrolRadius; }

  public double getPatrolIntervalMs() { return patrolIntervalMs; }
  public void setPatrolIntervalMs(double patrolIntervalMs) { this.patrolIntervalMs = patrolIntervalMs; }

  /** Sets the point the entity is currently walking to, in world coordinates. The scene chooses it. */
  public void setPatrolGoal(double x, double y) { this.patrolGoalX = x; this.patrolGoalY = y; this.hasPatrolGoal = true; }
  public void clearPatrolGoal() { this.hasPatrolGoal = false; }
  public boolean hasPatrolGoal() { return hasPatrolGoal; }
  public double getPatrolGoalX() { return patrolGoalX; }
  public double getPatrolGoalY() { return patrolGoalY; }
  /** Returns the time since the current patrol goal was chosen. */
  public double getPatrolElapsed() { return patrolElapsedMs; }
  public void setPatrolElapsed(double ms) { this.patrolElapsedMs = ms; }

  public boolean isRequiresLineOfSight() { return requiresLineOfSight; }
  public void setRequiresLineOfSight(boolean requiresLineOfSight) { this.requiresLineOfSight = requiresLineOfSight; }

  /**
   * Returns how far the entity may go from its starting position before it turns back when the target is also
   * that far away. Zero or less means no limit.
   */
  public double getGuardRadius() { return guardRadius; }
  public void setGuardRadius(double guardRadius) { this.guardRadius = guardRadius; }

  /**
   * Returns the distance within which the entity moves away from its target instead of attacking. Zero or
   * less means that it never flees.
   */
  public double getFleeDistance() { return fleeDistance; }
  public void setFleeDistance(double fleeDistance) { this.fleeDistance = fleeDistance; }

  public double getLastDirX() { return lastDirX; }
  public double getLastDirY() { return lastDirY; }
  /** Remembers the last direction of movement, which the scene uses to smooth turns. */
  public void setLastDir(double x, double y) { this.lastDirX = x; this.lastDirY = y; }
}
