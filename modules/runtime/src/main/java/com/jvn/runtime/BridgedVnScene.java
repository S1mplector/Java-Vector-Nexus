package com.jvn.runtime;

import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;

/**
 * VnScene that notifies callbacks when its script finishes and when it exits, so JES can resume.
 */
public class BridgedVnScene extends VnScene {
  private Runnable onExit;
  private Runnable onEnter;
  private Runnable onFinished;

  public BridgedVnScene(VnScenario scenario) {
    super(scenario);
  }

  public void setOnEnter(Runnable onEnter) { this.onEnter = onEnter; }
  public void setOnExit(Runnable onExit) { this.onExit = onExit; }
  /** Runs once, on the first update after the script reaches its end. */
  public void setOnFinished(Runnable onFinished) { this.onFinished = onFinished; }

  @Override
  public void update(long deltaMs) {
    super.update(deltaMs);
    if (onFinished == null || !getState().isScenarioComplete()) return;
    Runnable callback = onFinished;
    onFinished = null;
    callback.run();
  }

  @Override
  public void onEnter() {
    if (onEnter != null) {
      try { onEnter.run(); } catch (Exception ignored) {
        // reason: lifecycle callback must not interrupt scene transitions
      }
    }
    super.onEnter();
  }

  @Override
  public void onExit() {
    if (onExit != null) {
      try { onExit.run(); } catch (Exception ignored) {
        // reason: lifecycle callback must not interrupt scene transitions
      }
    }
    super.onExit();
  }
}
