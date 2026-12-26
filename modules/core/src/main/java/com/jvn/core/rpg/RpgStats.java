package com.jvn.core.rpg;

import java.io.Serializable;

/**
 * The combat values of a character. Attack, defense and speed consist of a base value and a bonus; their
 * getters return the sum.
 */
public class RpgStats implements Serializable {
  private double maxHp;
  private double hp;
  private double maxMp;
  private double mp;
  private double attack;
  private double defense;
  private double speed;
  private double attackBonus;
  private double defenseBonus;
  private double speedBonus;

  public double getMaxHp() { return maxHp; }
  /** Sets the maximum and lowers the current health to it if necessary. */
  public void setMaxHp(double maxHp) { this.maxHp = maxHp; if (hp > maxHp) hp = maxHp; }
  public double getHp() { return hp; }
  /** Sets the current health, limited to the maximum if that is above 0. It can be negative. */
  public void setHp(double hp) { this.hp = clampToMax(hp, maxHp); }
  public double getMaxMp() { return maxMp; }
  /** Sets the maximum and lowers the current magic points to it if necessary. */
  public void setMaxMp(double maxMp) { this.maxMp = maxMp; if (mp > maxMp) mp = maxMp; }
  public double getMp() { return mp; }
  /** Sets the current magic points, limited to the maximum if that is above 0. They can be negative. */
  public void setMp(double mp) { this.mp = clampToMax(mp, maxMp); }

  /** Returns the attack value including its bonus. */
  public double getAttack() { return attack + attackBonus; }
  public double getBaseAttack() { return attack; }
  public void setAttack(double attack) { this.attack = attack; }

  /** Returns the defense value including its bonus. */
  public double getDefense() { return defense + defenseBonus; }
  public double getBaseDefense() { return defense; }
  public void setDefense(double defense) { this.defense = defense; }

  /** Returns the speed including its bonus. */
  public double getSpeed() { return speed + speedBonus; }
  public double getBaseSpeed() { return speed; }
  public void setSpeed(double speed) { this.speed = speed; }

  public double getAttackBonus() { return attackBonus; }
  public void setAttackBonus(double attackBonus) { this.attackBonus = attackBonus; }
  public double getDefenseBonus() { return defenseBonus; }
  public void setDefenseBonus(double defenseBonus) { this.defenseBonus = defenseBonus; }
  public double getSpeedBonus() { return speedBonus; }
  public void setSpeedBonus(double speedBonus) { this.speedBonus = speedBonus; }

  /** Returns whether the health is used up. A character without a maximum health can't be dead. */
  public boolean isDead() { return maxHp > 0 && hp <= 0; }

  /** Returns an independent copy. */
  public RpgStats copy() {
    RpgStats c = new RpgStats();
    c.maxHp = maxHp; c.hp = hp;
    c.maxMp = maxMp; c.mp = mp;
    c.attack = attack; c.defense = defense; c.speed = speed;
    c.attackBonus = attackBonus; c.defenseBonus = defenseBonus; c.speedBonus = speedBonus;
    return c;
  }

  private double clampToMax(double v, double max) {
    if (max > 0 && v > max) return max;
    return v;
  }
}
