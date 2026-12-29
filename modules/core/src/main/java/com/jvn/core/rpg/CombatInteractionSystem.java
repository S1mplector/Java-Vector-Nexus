package com.jvn.core.rpg;

import com.jvn.core.math.Rect;
import com.jvn.core.physics.PhysicsWorld2D;
import com.jvn.core.tween.TweenRunner;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Finds what an attack at a point hits, and keeps the floating damage numbers. Reducing health and drawing the
 * numbers is left to the caller.
 */
public class CombatInteractionSystem {
  /**
   * An area in which a combatant can be hit, in world coordinates. The caller moves {@link #bounds} along with
   * the combatant.
   */
  public static class Hitbox {
    public String id;
    public int team;
    public Rect bounds = new Rect();
  }

  /** A number that rises and fades away over its lifetime. */
  public static class DamagePopup {
    public String text;
    public double x, y;
    public double alpha = 1.0;
    public double lifetimeMs = 800;
    public double elapsedMs = 0;
  }

  private final PhysicsWorld2D world;
  private final List<Hitbox> hitboxes = new ArrayList<>();
  private final List<DamagePopup> popups = new ArrayList<>();
  private final TweenRunner tweens;

  /**
   * Creates the system. Both arguments are only kept; nothing here uses them yet.
   *
   * @param world the physics world
   * @param tweens the running tweens
   */
  public CombatInteractionSystem(PhysicsWorld2D world, TweenRunner tweens) {
    this.world = world;
    this.tweens = tweens;
  }

  /** Adds a hitbox. {@code null} is ignored. */
  public void registerHitbox(Hitbox hb) { if (hb != null) hitboxes.add(hb); }
  /** Removes all hitboxes. */
  public void clearHitboxes() { hitboxes.clear(); }

  /**
   * Returns the hitboxes that contain a point, except those of the attacker's own team.
   *
   * @param x horizontal position in world coordinates
   * @param y vertical position in world coordinates
   * @param attackerTeam team that can't be hit
   * @return a new list in the order in which the hitboxes were added
   */
  public List<Hitbox> getTargetsAt(double x, double y, int attackerTeam) {
    List<Hitbox> out = new ArrayList<>();
    for (Hitbox hb : hitboxes) {
      if (hb.team == attackerTeam) continue;
      if (hb.bounds.contains(x, y)) out.add(hb);
    }
    return out;
  }

  /** Shows a text that floats up from a point in world coordinates and disappears after 800 ms. */
  public void spawnDamagePopup(String text, double x, double y) {
    DamagePopup p = new DamagePopup();
    p.text = text;
    p.x = x;
    p.y = y;
    popups.add(p);
  }

  /** Returns the live list of popups that are shown. */
  public List<DamagePopup> getPopups() { return popups; }

  /**
   * Moves the popups up by 20 units per second, fades them and removes those that have ended.
   *
   * @param deltaMs time passed in milliseconds; does nothing if it isn't positive
   */
  public void update(long deltaMs) {
    if (deltaMs <= 0) return;
    Iterator<DamagePopup> it = popups.iterator();
    while (it.hasNext()) {
      DamagePopup p = it.next();
      p.elapsedMs += deltaMs;
      double t = Math.min(1.0, p.elapsedMs / p.lifetimeMs);
      p.alpha = 1.0 - t;
      p.y -= deltaMs * 0.02; // float up
      if (p.elapsedMs >= p.lifetimeMs) it.remove();
    }
  }
}
