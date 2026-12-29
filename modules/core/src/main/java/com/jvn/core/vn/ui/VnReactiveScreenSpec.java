package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import java.util.List;

/**
 * The definition of an overlay screen as an author wrote it. Texts may contain variables, and conditions decide
 * what is shown. {@link VnReactiveScreenLoader} reads it, and {@link VnReactiveOverlayScreenSpec} evaluates it
 * while the screen is open.
 *
 * @param id identifier of the screen
 * @param title title; the id if it is missing
 * @param text text of the screen
 * @param visibleIf condition for showing it; empty for always
 * @param x left edge as a fraction of the viewport
 * @param y top edge as a fraction of the viewport
 * @param width width as a fraction of the viewport, 0.05 through 1
 * @param height height as a fraction of the viewport, 0.05 through 1
 * @param modal whether the story can't be used while it is open
 * @param dimBackground whether the story behind it is darkened
 * @param dismissOnAdvance whether advancing the story closes it
 * @param callScreen whether the story waits for its result
 * @param timerMs time until the timer action in milliseconds, or 0 for no timer
 * @param timerAction what happens when the time is up: by default {@code return} for a screen with a result and
 *     {@code hide} for others
 * @param timerTarget what that action applies to
 * @param returnKey variable that receives the result; by default {@code screen.return.} and the id
 * @param buttons the buttons in their order
 * @param facet the interface tree; empty if there is none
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

  /** Creates a definition without an interface tree. */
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
   * A button whose label and state follow the story's variables.
   *
   * @param id identifier, unique within the screen
   * @param label text shown; the id if it is missing
   * @param action what pressing it does; {@code noop} if it is missing
   * @param target what the action applies to
   * @param enabled whether it can be pressed at all
   * @param enabledIf condition for being able to press it; empty for always
   * @param visibleIf condition for showing it; empty for always
   * @param x left edge as a fraction of the coordinate space
   * @param y top edge as a fraction of the coordinate space
   * @param width width as a fraction of the coordinate space
   * @param height height as a fraction of the coordinate space
   * @param coordinateSpace {@code screen} or {@code viewport}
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
    /** Trims the texts, fills in defaults and limits positions and sizes to their ranges. */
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

  /** Returns the value, or the fallback if it is infinite or not a number. */
  private static double sane(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
