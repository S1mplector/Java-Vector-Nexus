package com.jvn.scripting.jes.runtime;

/**
 * Health, magic and combat values of an entity. Current health and magic can't exceed their maximum, but a
 * maximum of zero or less means no limit. Equipment changes the bonuses and leaves the base values alone.
 */
public class Stats {
  private double maxHp;
  private double hp;
  private double maxMp;
  private double mp;
  private double atk;
  private double def;
  private double speed;
  private String deathCall;
  private boolean removeOnDeath;
  private double atkBonus;
  private double defBonus;
  private double speedBonus;

  /** Returns the maximum health. Zero or less means no limit. */
  public double getMaxHp() { return maxHp; }

  /** Sets the maximum health and lowers the current health to it if necessary. */
  public void setMaxHp(double maxHp) {
    this.maxHp = maxHp;
    if (maxHp > 0 && hp > maxHp) {
      hp = maxHp;
    }
  }

  /** Returns the current health. */
  public double getHp() { return hp; }

  /** Sets the health, limited to the maximum. Set the maximum first. Negative values are kept. */
  public void setHp(double hp) {
    this.hp = hp;
    if (maxHp > 0 && this.hp > maxHp) {
      this.hp = maxHp;
    }
  }

  /** Returns the maximum magic points. Zero or less means no limit. */
  public double getMaxMp() { return maxMp; }

  /** Sets the maximum magic points and lowers the current ones to it if necessary. */
  public void setMaxMp(double maxMp) {
    this.maxMp = maxMp;
    if (maxMp > 0 && mp > maxMp) {
      mp = maxMp;
    }
  }

  /** Returns the current magic points. */
  public double getMp() { return mp; }

  /** Sets the magic points, limited to the maximum. Set the maximum first. Negative values are kept. */
  public void setMp(double mp) {
    this.mp = mp;
    if (maxMp > 0 && this.mp > maxMp) {
      this.mp = maxMp;
    }
  }

  /** Returns the attack value including the bonus. */
  public double getAtk() { return atk + atkBonus; }
  /** Returns the attack value without the bonus. */
  public double getBaseAtk() { return atk; }

  /** Sets the attack value without the bonus. */
  public void setAtk(double atk) { this.atk = atk; }

  /** Returns the amount that is added to the base attack value. */
  public double getAtkBonus() { return atkBonus; }

  /** Sets the amount that is added to the base attack value. */
  public void setAtkBonus(double atkBonus) { this.atkBonus = atkBonus; }

  /** Returns the defense value including the bonus. */
  public double getDef() { return def + defBonus; }
  /** Returns the defense value without the bonus. */
  public double getBaseDef() { return def; }

  /** Sets the defense value without the bonus. */
  public void setDef(double def) { this.def = def; }

  /** Returns the amount that is added to the base defense value. */
  public double getDefBonus() { return defBonus; }

  /** Sets the amount that is added to the base defense value. */
  public void setDefBonus(double defBonus) { this.defBonus = defBonus; }

  /** Returns the speed including the bonus. */
  public double getSpeed() { return speed + speedBonus; }
  /** Returns the speed without the bonus. */
  public double getBaseSpeed() { return speed; }

  /** Sets the speed without the bonus. */
  public void setSpeed(double speed) { this.speed = speed; }

  /** Returns the amount that is added to the base speed. */
  public double getSpeedBonus() { return speedBonus; }

  /** Sets the amount that is added to the base speed. */
  public void setSpeedBonus(double speedBonus) { this.speedBonus = speedBonus; }

  /** Returns the call to invoke when damage brings the health to zero, or {@code null} for none. */
  public String getDeathCall() { return deathCall; }

  /** Sets the call to invoke when damage brings the health to zero; {@code null} for none. */
  public void setDeathCall(String deathCall) { this.deathCall = deathCall; }

  /** Returns whether the entity is removed from the scene when damage brings its health to zero. */
  public boolean isRemoveOnDeath() { return removeOnDeath; }

  /** Sets whether the entity is removed from the scene when damage brings its health to zero. */
  public void setRemoveOnDeath(boolean removeOnDeath) { this.removeOnDeath = removeOnDeath; }

  /** Returns whether the health is used up. An entity without a maximum health is never dead. */
  public boolean isDead() { return maxHp > 0 && hp <= 0; }
}
