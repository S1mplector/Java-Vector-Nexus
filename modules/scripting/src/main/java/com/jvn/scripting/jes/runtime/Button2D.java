package com.jvn.scripting.jes.runtime;

import com.jvn.core.scene2d.Blitter2D;
import com.jvn.core.scene2d.Entity2D;

/**
 * A rectangular button of a JES scene that invokes a named call.
 *
 * <p>The button only stores its state and draws itself. {@code JesScene2D} compares it with the pointer on
 * every update, sets the hovered and pressed colors, and invokes the call at the moment the left mouse button
 * goes down inside it, not when it is released. The call gets a copy of the button's properties with the
 * position of the mouse as {@code x} and {@code y} and 1.0 as {@code value}. Invisible buttons are ignored.
 */
public class Button2D extends Entity2D {
  private double width;
  private double height;
  private String text = "";
  private String call;
  private final java.util.Map<String,Object> props = new java.util.HashMap<>();

  private double[] normal = new double[]{0.18, 0.18, 0.18, 0.9};
  private double[] hover = new double[]{0.24, 0.24, 0.24, 0.95};
  private double[] pressed = new double[]{0.3, 0.3, 0.3, 1.0};
  private double[] textColor = new double[]{0.9, 0.9, 0.9, 1.0};
  private double fontSize = 14;

  private boolean hovered;
  private boolean down;

  /** Creates a button with a size in world units. */
  public Button2D(double w, double h) {
    this.width = w;
    this.height = h;
  }

  /** Sets the size of the drawn and clickable area in world units. */
  public void setSize(double w, double h) { this.width = w; this.height = h; }
  /** Returns the width in world units. */
  public double getWidth() { return width; }
  /** Returns the height in world units. */
  public double getHeight() { return height; }

  /** Sets the text drawn in the middle of the button; {@code null} for none. */
  public void setText(String t) { this.text = t == null ? "" : t; }
  /** Returns the button's text, never {@code null}. */
  public String getText() { return text; }

  /** Sets the name of the call to invoke when the button is pressed; blank or {@code null} for none. */
  public void setCall(String call) { this.call = call; }
  /** Returns the name of the call to invoke when the button is pressed, or {@code null} for none. */
  public String getCall() { return call; }
  /**
   * Returns the live, mutable map of properties passed to the call. The scene adds {@code x}, {@code y} and
   * {@code value} to a copy of it.
   */
  public java.util.Map<String,Object> getProps() { return props; }

  /**
   * Sets the background color of each state and the text color, as red, green, blue and alpha from 0 to 1. A
   * {@code null} or shorter array leaves that color unchanged. The arrays are kept, not copied.
   */
  public void setColors(double[] normal, double[] hover, double[] pressed, double[] textColor) {
    if (normal != null && normal.length >= 4) this.normal = normal;
    if (hover != null && hover.length >= 4) this.hover = hover;
    if (pressed != null && pressed.length >= 4) this.pressed = pressed;
    if (textColor != null && textColor.length >= 4) this.textColor = textColor;
  }

  /** Sets the size of the text in world units. */
  public void setFontSize(double size) { this.fontSize = size; }
  /** Sets whether the button is drawn as hovered. The scene updates this from the pointer. */
  public void setHovered(boolean h) { this.hovered = h; }
  /** Sets whether the button is drawn as pressed. This doesn't invoke its call. */
  public void setDown(boolean d) { this.down = d; }
  /** Returns whether the pointer is over the button. */
  public boolean isHovered() { return hovered; }
  /** Returns whether the button is drawn as pressed. */
  public boolean isDown() { return down; }

  @Override
  public void render(Blitter2D b) {
    double[] c = down ? pressed : (hovered ? hover : normal);
    b.push();
    b.setFill(c[0], c[1], c[2], c[3]);
    b.fillRect(0, 0, width, height);
    // text centered
    if (text != null && !text.isBlank()) {
      b.setFill(textColor[0], textColor[1], textColor[2], textColor[3]);
      b.setFont("SansSerif", fontSize, false);
      double tw = b.measureTextWidth(text, fontSize, false);
      double tx = (width - tw) * 0.5;
      double ty = (height + fontSize * 0.5) * 0.5;
      b.drawText(text, tx, ty, fontSize, false);
    }
    b.pop();
  }
}
