package com.jvn.scripting.jes.runtime;

import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.Entity2D;

/**
 * A horizontal slider of a JES scene that invokes a named call while its value changes.
 *
 * <p>The slider stores its range and value and draws itself. {@code JesScene2D} handles the mouse: a drag
 * starts with a press inside the slider and goes on until the button is released, also outside of it. Each
 * noticeable change invokes the call with the new {@code value}.
 */
public class Slider2D extends Entity2D {
  private double width;
  private double height;
  private double min = 0;
  private double max = 1;
  private double value = 0;
  private String call;
  private final java.util.Map<String,Object> props = new java.util.HashMap<>();
  private boolean dragging;

  private double[] trackColor = new double[]{0.18, 0.18, 0.18, 0.9};
  private double[] fillColor = new double[]{0.3, 0.6, 0.9, 0.9};
  private double[] knobColor = new double[]{0.9, 0.9, 0.9, 1.0};

  /** Creates a slider with a size in world units and a range from 0 to 1. */
  public Slider2D(double w, double h) { this.width = w; this.height = h; }

  /** Sets the size of the drawn and clickable area in world units. */
  public void setSize(double w, double h) { this.width = w; this.height = h; }
  /** Returns the width in world units. */
  public double getWidth() { return width; }
  /** Returns the height in world units. */
  public double getHeight() { return height; }

  /**
   * Sets the lowest and highest value and moves the current value into the range. If {@code max} is not above
   * {@code min}, it is set just above it.
   */
  public void setRange(double min, double max) { this.min = min; this.max = max; clamp(); }
  /** Sets the value, limited to the range. This doesn't invoke the slider's call. */
  public void setValue(double v) { this.value = v; clamp(); }
  /** Returns the current value, which is within the range. */
  public double getValue() { return value; }

  /**
   * Sets the name of the call to invoke when the player changes the value; blank or {@code null} for none.
   */
  public void setCall(String call) { this.call = call; }
  /** Returns the name of the call to invoke when the player changes the value, or {@code null} for none. */
  public String getCall() { return call; }
  /**
   * Returns the live, mutable map of properties passed to the call. The scene adds {@code value} to a copy of
   * it.
   */
  public java.util.Map<String,Object> getProps() { return props; }

  /**
   * Sets the colors as red, green, blue and alpha from 0 to 1. A {@code null} or shorter array leaves that
   * color unchanged. The arrays are kept, not copied.
   */
  public void setColors(double[] track, double[] fill, double[] knob) {
    if (track != null && track.length >= 4) this.trackColor = track;
    if (fill != null && fill.length >= 4) this.fillColor = fill;
    if (knob != null && knob.length >= 4) this.knobColor = knob;
  }

  /** Sets whether the player is dragging the knob. The scene updates this from the pointer. */
  public void setDragging(boolean dragging) { this.dragging = dragging; }
  /** Returns whether the player is dragging the knob. */
  public boolean isDragging() { return dragging; }

  /** Returns the distance of a value from the slider's left edge, limited to the slider's width. */
  public double valueToPixel(double v) {
    double t = (v - min) / (max - min);
    t = Math.max(0, Math.min(1, t));
    return t * width;
  }

  /**
   * Sets the value from a distance to the slider's left edge. Points outside the slider give the lowest or
   * highest value.
   */
  public void setFromPixel(double px) {
    double t = Math.max(0, Math.min(1, px / width));
    this.value = min + t * (max - min);
  }

  /**
   * Makes the range valid and moves the value into it. If the maximum isn't above the minimum, it becomes a
   * tiny bit larger than the minimum, so that nothing is divided by zero.
   */
  private void clamp() {
    if (max <= min) max = min + 1e-6;
    if (value < min) value = min;
    if (value > max) value = max;
  }

  @Override
  public void render(Blitter2D b) {
    b.push();
    // track
    b.setFill(trackColor[0], trackColor[1], trackColor[2], trackColor[3]);
    b.fillRect(0, height * 0.35, width, height * 0.3);
    // fill
    double fx = valueToPixel(value);
    b.setFill(fillColor[0], fillColor[1], fillColor[2], fillColor[3]);
    b.fillRect(0, height * 0.35, fx, height * 0.3);
    // knob
    double kw = Math.max(height * 0.6, 8);
    double kh = kw;
    double kx = fx - kw * 0.5;
    double ky = (height - kh) * 0.5;
    b.setFill(knobColor[0], knobColor[1], knobColor[2], knobColor[3]);
    b.fillRect(kx, ky, kw, kh);
    b.pop();
  }
}
