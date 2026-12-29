package com.jvn.fx.render;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.render.InputSource;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

/**
 * Adapts JavaFX input events to the platform-agnostic {@code InputSource} interface.
 */
public class FxInputSource implements InputSource {
  private static final Logger log = LoggerFactory.getLogger(FxInputSource.class);

  private final InputSource delegate;

  /** Creates an adapter that passes events on to another input source. */
  public FxInputSource(InputSource delegate) {
    this.delegate = delegate;
  }

  /** Passes on a pressed or released key. */
  public void handleKeyEvent(KeyEvent e) {
    int keyCode = fxKeyCodeToInt(e.getCode());
    char keyChar = e.getText() != null && !e.getText().isEmpty() ? e.getText().charAt(0) : '\0';
    boolean pressed = e.getEventType() == KeyEvent.KEY_PRESSED;
    delegate.onKeyEvent(keyCode, keyChar, pressed);
  }

  /** Passes on a mouse event. Movements have the button -1. */
  public void handleMouseEvent(MouseEvent e) {
    double x = e.getX();
    double y = e.getY();
    int button = fxMouseButtonToInt(e.getButton());
    boolean pressed = e.getEventType() == MouseEvent.MOUSE_PRESSED;

    if (e.getEventType() == MouseEvent.MOUSE_MOVED || e.getEventType() == MouseEvent.MOUSE_ENTERED || e.getEventType() == MouseEvent.MOUSE_EXITED) {
      delegate.onMouseEvent(x, y, -1, false);
    } else {
      delegate.onMouseEvent(x, y, button, pressed);
    }
  }

  /** Passes on a scroll event with its position and distances. */
  public void handleScrollEvent(javafx.scene.input.ScrollEvent e) {
    double x = e.getX();
    double y = e.getY();
    double deltaX = e.getDeltaX();
    double deltaY = e.getDeltaY();
    delegate.onScrollEvent(x, y, deltaX, deltaY);
  }

  /** Returns the number of a key as JavaFX gives it, or -1 for {@code null}. */
  private int fxKeyCodeToInt(KeyCode code) {
    // Map JavaFX KeyCode to a consistent integer representation
    // Using the code's ordinal as a stable identifier
    if (code == null) return -1;
    return code.getCode();
  }

  /**
   * Returns the number of a mouse button as {@link com.jvn.render.InputSource} defines it: 0 for left, 1 for
   * middle, 2 for right and -1 for all others.
   */
  private int fxMouseButtonToInt(MouseButton button) {
    if (button == null) return -1;
    return switch (button) {
      case PRIMARY -> 0;
      case MIDDLE -> 1;
      case SECONDARY -> 2;
      default -> -1;
    };
  }
}
