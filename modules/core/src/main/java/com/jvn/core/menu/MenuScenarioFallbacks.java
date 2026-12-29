package com.jvn.core.menu;

import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnScene;

/** Makes the stand-ins that menus open when a story script can't be loaded. */
final class MenuScenarioFallbacks {
  private MenuScenarioFallbacks() {
  }

  /**
   * Returns an empty scene that shows the error overlay for the failed script.
   *
   * @param scriptName the script; blank shows {@code <unspecified>}
   * @param cause may be {@code null}
   */
  static VnScene scriptLoadErrorScene(String scriptName, Exception cause) {
    String script = scriptName == null || scriptName.isBlank() ? "<unspecified>" : scriptName.trim();
    VnScene scene = new VnScene(new VnScenarioBuilder("script_load_error")
        .label("start")
        .end()
        .build());
    scene.getState().setSourceScriptName(script);
    scene.setActiveError(VnErrorOverlay.fromScriptLoadFailure(script, cause));
    return scene;
  }

  /**
   * Returns a short story whose dialogue names the script and the reason why it couldn't be loaded.
   *
   * @param scriptName the script; blank shows {@code <unspecified>}
   * @param cause may be {@code null}
   */
  static VnScenario missingScriptScenario(String scriptName, Exception cause) {
    String script = scriptName == null || scriptName.isBlank() ? "<unspecified>" : scriptName.trim();
    String detail = cause == null
        ? "unknown error"
        : (cause.getMessage() == null || cause.getMessage().isBlank() ? cause.toString() : cause.getMessage());
    return new VnScenarioBuilder("missing_script")
        .label("start")
        .dialogue("System", "Unable to load script: " + script)
        .dialogue("System", "Details: " + detail)
        .end()
        .build();
  }
}
