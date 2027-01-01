package com.jvn.core.vn.ui;

import com.jvn.core.localization.Localization;
import com.jvn.core.vn.VnConditionEvaluator;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.VnVariableInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * An open screen whose texts, buttons and conditions follow the story's variables.
 *
 * <p>The getters evaluate the definition again on each call, so a renderer always shows the current values.
 * Position, size, timer and kind are fixed when the screen is opened. Texts are translated first, and then
 * variables in them are replaced. A condition that can't be evaluated counts as met.
 */
public final class VnReactiveOverlayScreenSpec extends VnOverlayScreenSpec {
  private final VnReactiveScreenSpec definition;
  private final VnState state;
  private final boolean callScreenOverride;

  /**
   * Opens a screen.
   *
   * @param definition the screen as loaded; {@code null} gives an empty screen
   * @param state the story whose variables are used; {@code null} for none
   * @param callScreenOverride whether the story waits for the result even if the definition doesn't say so; the
   *     screen is then modal and advancing doesn't close it
   */
  public VnReactiveOverlayScreenSpec(VnReactiveScreenSpec definition, VnState state, boolean callScreenOverride) {
    super(
        definition == null ? "screen" : definition.id(),
        definition == null ? "" : definition.title(),
        definition == null ? "" : definition.text(),
        definition == null ? 0.18 : definition.x(),
        definition == null ? 0.18 : definition.y(),
        definition == null ? 0.64 : definition.width(),
        definition == null ? 0.42 : definition.height(),
        definition != null && (definition.modal() || callScreenOverride),
        definition == null || definition.dimBackground(),
        definition != null && callScreenOverride ? false : definition == null || definition.dismissOnAdvance(),
        definition != null && (definition.callScreen() || callScreenOverride),
        definition == null ? 0L : definition.timerMs(),
        definition == null ? "hide" : definition.timerAction(),
        definition == null ? "" : definition.timerTarget(),
        definition == null ? "screen.return" : definition.returnKey(),
        List.of()
    );
    this.definition = definition;
    this.state = state;
    this.callScreenOverride = callScreenOverride;
  }

  @Override
  public VnReactiveOverlayScreenSpec copyFor(VnState state) {
    VnReactiveOverlayScreenSpec copy = new VnReactiveOverlayScreenSpec(definition, state, callScreenOverride);
    copy.tick(copy.getTimerRemainingMs() - getTimerRemainingMs());
    return copy;
  }

  /** Returns the screen as loaded, or {@code null} if it was opened without one. */
  public VnReactiveScreenSpec getDefinition() {
    return definition;
  }

  /** Returns the interface tree. It is empty for a screen without one, never {@code null}. */
  public VnFacetSpec getFacet() {
    return definition == null ? new VnFacetSpec("root", List.of()) : definition.facet();
  }

  /** Returns whether an element's condition is met now. One without a condition is visible. */
  public boolean isFacetNodeVisible(VnFacetSpec.Node node) {
    return node != null && evalBool(node.visibleIf(), true);
  }

  /** Returns a text with its variables replaced by their current values. */
  public String resolveFacetText(String raw) {
    return resolveText(raw);
  }

  /** Returns the current number that a text stands for, or the fallback if it isn't a number. */
  public double resolveFacetNumber(String raw, double fallback) {
    String value = resolveText(raw);
    if (value == null || value.isBlank()) return fallback;
    try {
      return Double.parseDouble(value.trim());
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  /** Returns whether the screen's condition is met now. */
  public boolean isVisibleNow() {
    return definition == null || evalBool(definition.visibleIf(), true);
  }

  /** Returns the title, translated and with current values. */
  @Override
  public String getTitle() {
    return resolveText(definition == null ? "" : definition.title());
  }

  /** Returns the text, translated and with current values. */
  @Override
  public String getText() {
    return resolveText(definition == null ? "" : definition.text());
  }

  /**
   * Returns the buttons whose conditions are met now, with current texts. Empty while the screen itself is
   * hidden. A button is disabled if the definition says so or its own condition isn't met.
   */
  @Override
  public List<VnOverlayButtonSpec> getButtons() {
    if (definition == null || definition.buttons().isEmpty() || !isVisibleNow()) return List.of();
    List<VnOverlayButtonSpec> out = new ArrayList<>();
    for (VnReactiveScreenSpec.Button button : definition.buttons()) {
      if (button == null || !evalBool(button.visibleIf(), true)) continue;
      boolean enabled = button.enabled() && evalBool(button.enabledIf(), true);
      out.add(new VnOverlayButtonSpec(
          button.id(),
          definition.id(),
          resolveText(button.label()),
          resolveText(button.action()),
          resolveText(button.target()),
          enabled,
          button.x(),
          button.y(),
          button.width(),
          button.height(),
          button.coordinateSpace()
      ));
    }
    return List.copyOf(out);
  }

  /** Translates a text and replaces its variables. {@code null} gives an empty text. */
  private String resolveText(String raw) {
    if (raw == null) return "";
    String translated = Localization.translateText(raw);
    Map<String, Object> variables = state == null ? Map.of() : state.getVariables();
    return VnVariableInterpolator.interpolate(translated, variables);
  }

  /**
   * Evaluates a condition with the story's variables. Returns the fallback if it is blank or can't be
   * evaluated.
   */
  private boolean evalBool(String expression, boolean fallback) {
    if (expression == null || expression.isBlank()) return fallback;
    try {
      return VnConditionEvaluator.evaluate(expression, state == null ? Map.of() : state.getVariables());
    } catch (Exception ex) {
      return fallback;
    }
  }
}
