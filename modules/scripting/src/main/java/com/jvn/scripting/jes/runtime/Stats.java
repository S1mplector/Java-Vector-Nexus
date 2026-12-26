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

  public double getMaxHp() { return maxHp; }

  public void setMaxHp(double maxHp) {
    this.maxHp = maxHp;
    if (maxHp > 0 && hp > maxHp) {
      hp = maxHp;
    }
  }

  public double getHp() { return hp; }

  /** Sets the health, limited to the maximum. Set the maximum first. Negative values are kept. */
  public void setHp(double hp) {
    this.hp = hp;
    if (maxHp > 0 && this.hp > maxHp) {
      this.hp = maxHp;
    }
  }

  public double getMaxMp() { return maxMp; }

  public void setMaxMp(double maxMp) {
    this.maxMp = maxMp;
    if (maxMp > 0 && mp > maxMp) {
      mp = maxMp;
    }
  }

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
  public double getBaseAtk() { return atk; }

  public void setAtk(double atk) { this.atk = atk; }

  public double getAtkBonus() { return atkBonus; }

  public void setAtkBonus(double atkBonus) { this.atkBonus = atkBonus; }

  /** Returns the defense value including the bonus. */
  public double getDef() { return def + defBonus; }
  public double getBaseDef() { return def; }

  public void setDef(double def) { this.def = def; }

  public double getDefBonus() { return defBonus; }

  public void setDefBonus(double defBonus) { this.defBonus = defBonus; }

  /** Returns the speed including the bonus. */
  public double getSpeed() { return speed + speedBonus; }
  public double getBaseSpeed() { return speed; }

  public void setSpeed(double speed) { this.speed = speed; }

  public double getSpeedBonus() { return speedBonus; }

  public void setSpeedBonus(double speedBonus) { this.speedBonus = speedBonus; }

  /** Returns the call to invoke when damage brings the health to zero, or {@code null} for none. */
  public String getDeathCall() { return deathCall; }

  public void setDeathCall(String deathCall) { this.deathCall = deathCall; }

  /** Returns whether the entity is removed from the scene when damage brings its health to zero. */
  public boolean isRemoveOnDeath() { return removeOnDeath; }

  public void setRemoveOnDeath(boolean removeOnDeath) { this.removeOnDeath = removeOnDeath; }

  /** Returns whether the health is used up. An entity without a maximum health is never dead. */
  public boolean isDead() { return maxHp > 0 && hp <= 0; }
}
