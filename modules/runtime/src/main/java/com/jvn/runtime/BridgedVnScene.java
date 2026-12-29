package com.jvn.runtime;

import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A story scene that reports when it is entered, when its script has finished and when it is left.
 *
 * <p>{@link JesVnBridge} uses it to show a story on top of a JES scene and to continue that scene afterwards.
 * The callbacks are optional. An exception from the enter or exit callback is logged, so that the scene change
 * still happens; one from the finish callback isn't caught here.
 */
public class BridgedVnScene extends VnScene {
  private static final Logger log = LoggerFactory.getLogger(BridgedVnScene.class);
  private Runnable onExit;
  private Runnable onEnter;
  private Runnable onFinished;

  /** Creates a scene for a story without callbacks. */
  public BridgedVnScene(VnScenario scenario) {
    super(scenario);
  }

  /** Sets what runs each time before the scene is entered. Its exceptions are only logged. */
  public void setOnEnter(Runnable onEnter) { this.onEnter = onEnter; }
  /** Sets what runs each time before the scene is left. Its exceptions are only logged. */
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
      try { onEnter.run(); } catch (Exception e) {
        // A failing callback must not interrupt the scene change.
        log.error("VN segment enter callback failed", e);
      }
    }
    super.onEnter();
  }

  @Override
  public void onExit() {
    if (onExit != null) {
      try { onExit.run(); } catch (Exception e) {
        // A failing callback must not interrupt the scene change.
        log.error("VN segment exit callback failed", e);
      }
    }
    super.onExit();
  }
}
