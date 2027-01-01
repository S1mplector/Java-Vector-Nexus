package com.jvn.core.vn.ui;

import com.jvn.core.math.Scalars;
import com.jvn.core.text.TextValues;
import com.jvn.core.vn.VnState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A screen shown over the story, with text, buttons and an optional timer. Positions and sizes are fractions of
 * the viewport.
 *
 * <p>{@code VnState} keeps the open screens in a stack and moves their timers on. Everything but the timer
 * stays as it was created. {@link VnReactiveOverlayScreenSpec} is a screen whose texts and buttons follow the
 * story's variables.
 */
public class VnOverlayScreenSpec {
  private final String id;
  private final String title;
  private final String text;
  private final boolean modal;
  private final boolean dimBackground;
  private final boolean dismissOnAdvance;
  private final boolean callScreen;
  private final String returnKey;
  private final String timerAction;
  private final String timerTarget;
  private final List<VnOverlayButtonSpec> buttons;
  private final double x;
  private final double y;
  private final double width;
  private final double height;
  private long timerRemainingMs;

  /**
   * Creates a screen. Missing texts are replaced with defaults, and positions and sizes are limited to their
   * ranges.
   *
   * @param x left edge
   * @param y top edge
   * @param width width, 0.05 through 1
   * @param height height, 0.05 through 1
   * @param modal whether the story can't be used while it is open
   * @param dimBackground whether the story behind it is darkened
   * @param dismissOnAdvance whether advancing the story closes it
   * @param callScreen whether the story waits for its result
   * @param timerMs time until the timer action in milliseconds, or 0 for no timer
   * @param timerAction what happens when the time is up; blank means {@code hide}
   * @param timerTarget what that action applies to
   * @param returnKey variable that receives the result; blank means {@code screen.return}
   * @param buttons the buttons; {@code null} for none
   */
  public VnOverlayScreenSpec(
      String id,
      String title,
      String text,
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
      List<VnOverlayButtonSpec> buttons
  ) {
    this.id = TextValues.trimOr(id, "screen");
    this.title = TextValues.trimOr(title, "");
    this.text = TextValues.trimOr(text, "");
    this.x = Scalars.clamp01(sane(x, 0.18));
    this.y = Scalars.clamp01(sane(y, 0.18));
    this.width = Scalars.clamp(sane(width, 0.64), 0.05, 1.0);
    this.height = Scalars.clamp(sane(height, 0.42), 0.05, 1.0);
    this.modal = modal;
    this.dimBackground = dimBackground;
    this.dismissOnAdvance = dismissOnAdvance;
    this.callScreen = callScreen;
    this.timerRemainingMs = Math.max(0L, timerMs);
    this.timerAction = TextValues.trimOr(timerAction, "hide");
    this.timerTarget = TextValues.trimOr(timerTarget, "");
    this.returnKey = TextValues.trimOr(returnKey, "screen.return");
    this.buttons = buttons == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(buttons));
  }

  /** A screen with its own countdown, bound to the destination story if reactive. */
  public VnOverlayScreenSpec copyFor(VnState state) {
    return new VnOverlayScreenSpec(id, title, text, x, y, width, height, modal, dimBackground, dismissOnAdvance,
        callScreen, timerRemainingMs, timerAction, timerTarget, returnKey, buttons);
  }

  public String getId() { return id; }
  public String getTitle() { return title; }
  public String getText() { return text; }
  public double getX() { return x; }
  public double getY() { return y; }
  public double getWidth() { return width; }
  public double getHeight() { return height; }
  public boolean isModal() { return modal; }
  public boolean isDimBackground() { return dimBackground; }
  public boolean isDismissOnAdvance() { return dismissOnAdvance; }
  public boolean isCallScreen() { return callScreen; }
  public String getTimerAction() { return timerAction; }
  public String getTimerTarget() { return timerTarget; }
  public String getReturnKey() { return returnKey; }
  public List<VnOverlayButtonSpec> getButtons() { return buttons; }
  /** Milliseconds until the timer action, or 0 if there is no timer or it has run out. */
  public long getTimerRemainingMs() { return timerRemainingMs; }

  /**
   * Moves the timer on.
   *
   * @param deltaMs time passed in milliseconds
   * @return whether the time ran out with this call; {@code true} only once
   */
  public boolean tick(long deltaMs) {
    if (timerRemainingMs <= 0) return false;
    timerRemainingMs = Math.max(0L, timerRemainingMs - Math.max(0L, deltaMs));
    return timerRemainingMs == 0L;
  }

  /** Returns the value, or the fallback if it is infinite or not a number. */
  private static double sane(double value, double fallback) {
    return Double.isFinite(value) ? value : fallback;
  }
}
