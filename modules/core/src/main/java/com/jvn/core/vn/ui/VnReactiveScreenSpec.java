package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * Properties-backed reactive overlay screen definition.
 */
public record VnReactiveScreenSpec(
    String id,
    String title,
    String text,
    String visibleIf,
    double x,
    double y,
    double width,
    double height,
    boolean modal,
    boolean dimBackground,
    boolean dismissOnAdvance,
    boolean callScreen,
    long timerMs,
    String timerAction,
    String timerTarget,
    String returnKey,
    List<Button> buttons,
    VnFacetSpec facet
) {
  /** Trims the texts, fills in defaults and limits positions and sizes to their ranges. */
  public VnReactiveScreenSpec {
    id = TextValues.trimOr(id, "screen");
    title = TextValues.trimOr(title, id);
    text = TextValues.trimOr(text, "");
    visibleIf = TextValues.trimOr(visibleIf, "");
    x = Scalars.clamp01(sane(x, 0.18));
    y = Scalars.clamp01(sane(y, 0.18));
    width = Scalars.clamp(sane(width, 0.64), 0.05, 1.0);
    height = Scalars.clamp(sane(height, 0.42), 0.05, 1.0);
    timerMs = Math.max(0L, timerMs);
    timerAction = TextValues.trimOr(timerAction, callScreen ? "return" : "hide");
    timerTarget = TextValues.trimOr(timerTarget, "");
    returnKey = TextValues.trimOr(returnKey, "screen.return." + id);
    buttons = buttons == null ? List.of() : List.copyOf(buttons);
    facet = facet == null ? new VnFacetSpec("root", List.of()) : facet;
  }

  /** Backward-compatible constructor for legacy reactive screen definitions. */
  public VnReactiveScreenSpec(
      String id, String title, String text, String visibleIf,
      double x, double y, double width, double height,
      boolean modal, boolean dimBackground, boolean dismissOnAdvance,
      boolean callScreen, long timerMs, String timerAction, String timerTarget,
      String returnKey, List<Button> buttons
  ) {
    this(id, title, text, visibleIf, x, y, width, height, modal, dimBackground,
        dismissOnAdvance, callScreen, timerMs, timerAction, timerTarget,
        returnKey, buttons, new VnFacetSpec("root", List.of()));
  }

  /**
   * A button whose label and state follow the story's variables. See {@link VnOverlayButtonSpec} for the
   * other values.
   *
   * @param enabledIf condition for being able to press it; empty for always
   * @param visibleIf condition for showing it; empty for always
   */
  public record Button(
      String id,
      String label,
      String action,
      String target,
      boolean enabled,
      String enabledIf,
      String visibleIf,
      double x,
      double y,
      double width,
      double height,
      String coordinateSpace
  ) {
    public Button {
      id = TextValues.trimOr(id, "button");
      label = TextValues.trimOr(label, id);
      action = TextValues.trimOr(action, "noop");
      target = TextValues.trimOr(target, "");
      enabledIf = TextValues.trimOr(enabledIf, "");
      visibleIf = TextValues.trimOr(visibleIf, "");
      x = Scalars.clamp01(sane(x, 0.0));
      y = Scalars.clamp01(sane(y, 0.0));
      width = Scalars.clamp(sane(width, 0.25), 0.01, 1.0);
      height = Scalars.clamp(sane(height, 0.18), 0.01, 1.0);
      coordinateSpace = VnOverlayButtonSpec.normalizeCoordinateSpace(coordinateSpace);
    }
  }

  private static double sane(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
