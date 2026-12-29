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

  /** Returns the maximum health. */
  public double getMaxHp() { return maxHp; }
  /** Sets the maximum and lowers the current health to it if necessary. */
  public void setMaxHp(double maxHp) { this.maxHp = maxHp; if (hp > maxHp) hp = maxHp; }
  /** Returns the current health. */
  public double getHp() { return hp; }
  /** Sets the current health, limited to the maximum if that is above 0. It can be negative. */
  public void setHp(double hp) { this.hp = clampToMax(hp, maxHp); }
  /** Returns the maximum magic points. */
  public double getMaxMp() { return maxMp; }
  /** Sets the maximum and lowers the current magic points to it if necessary. */
  public void setMaxMp(double maxMp) { this.maxMp = maxMp; if (mp > maxMp) mp = maxMp; }
  /** Returns the current magic points. */
  public double getMp() { return mp; }
  /** Sets the current magic points, limited to the maximum if that is above 0. They can be negative. */
  public void setMp(double mp) { this.mp = clampToMax(mp, maxMp); }

  /** Returns the attack value including its bonus. */
  public double getAttack() { return attack + attackBonus; }
  /** Returns the attack value without its bonus. */
  public double getBaseAttack() { return attack; }
  /** Sets the attack value without its bonus. */
  public void setAttack(double attack) { this.attack = attack; }

  /** Returns the defense value including its bonus. */
  public double getDefense() { return defense + defenseBonus; }
  /** Returns the defense value without its bonus. */
  public double getBaseDefense() { return defense; }
  /** Sets the defense value without its bonus. */
  public void setDefense(double defense) { this.defense = defense; }

  /** Returns the speed including its bonus. */
  public double getSpeed() { return speed + speedBonus; }
  /** Returns the speed without its bonus. */
  public double getBaseSpeed() { return speed; }
  /** Sets the speed without its bonus. */
  public void setSpeed(double speed) { this.speed = speed; }

  /** Returns what is added to the attack value. */
  public double getAttackBonus() { return attackBonus; }
  /** Sets what is added to the attack value. */
  public void setAttackBonus(double attackBonus) { this.attackBonus = attackBonus; }
  /** Returns what is added to the defense value. */
  public double getDefenseBonus() { return defenseBonus; }
  /** Sets what is added to the defense value. */
  public void setDefenseBonus(double defenseBonus) { this.defenseBonus = defenseBonus; }
  /** Returns what is added to the speed. */
  public double getSpeedBonus() { return speedBonus; }
  /** Sets what is added to the speed. */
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

  /** Returns a value limited to the maximum. A maximum of 0 or less means that there is no limit. */
  private double clampToMax(double v, double max) {
    if (max > 0 && v > max) return max;
    return v;
  }
}
