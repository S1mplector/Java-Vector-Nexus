package com.jvn.editor.ui;

import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;

/** Source and state information for the preview debugger, independent of JavaFX. */
final class VnsDebuggerState {
  private VnsDebuggerState() {}

  static String source(VnScene scene, VnErrorOverlay error) {
    if (error != null && error.getSourceName() != null) return error.getSourceName();
    if (scene == null) return null;
    var node = scene.getState().getCurrentNode();
    return node != null && node.getSourceName() != null ? node.getSourceName() : scene.getState().getSourceScriptName();
  }

  static int targetLine(VnScene scene, VnErrorOverlay error) {
    if (error != null) return error.getLineNumber();
    var node = scene == null ? null : scene.getState().getCurrentNode();
    return node == null ? -1 : node.getSourceLine();
  }

  static String describe(VnState state) {
    var node = state.getCurrentNode();
    var out = new StringBuilder("Node ").append(state.getCurrentNodeIndex())
        .append(" · ").append(node == null ? "End" : node.getType())
        .append(" · Background ").append(state.getCurrentBackgroundId())
        .append("\nVariables ").append(state.getVariables());
    state.getVisibleCharacters().forEach((position, slot) -> character(out, position, slot));
    state.getDetachedCharacters().forEach((id, detached) -> character(out, id, detached.getSlot()));
    if (!state.getDynamicGroups().isEmpty()) out.append("\nGroups ").append(state.getDynamicGroups());
    for (var screen : state.getOverlayScreens()) out.append("\nOverlay ").append(screen.getId());
    var particles = state.getActiveParticleCommand();
    if (particles != null) out.append("\nParticles ").append(particles.getPreset());
    if (state.getActiveTransition() != null) out.append("\nTransition in progress");
    if (state.getFlashAlpha() > 0) out.append("\nFlash");
    if (state.getScreenShakeMagnitude() > 0) out.append("\nScreen shake");
    return out.toString();
  }

  private static void character(StringBuilder out, Object position, VnState.CharacterSlot slot) {
    out.append("\n").append(position).append(" · ").append(slot.getCharacterId())
        .append(" · ").append(slot.getExpression()).append(" · Layer ").append(slot.getLayerOrder());
  }
}
