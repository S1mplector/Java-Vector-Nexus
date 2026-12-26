package com.jvn.scripting.jes.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.graphics.Camera2D;
import com.jvn.core.input.Input;
import com.jvn.core.scene2d.Blitter2D;
import com.jvn.scripting.jes.JesLoader;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Deque;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Clicks widgets where they are drawn, so these tests also fail if drawing changes and clicking does not. */
class JesWidgetInputTest {
  private static final int BUTTON_WIDTH = 100;
  private static final int BUTTON_HEIGHT = 40;

  private JesScene2D scene;
  private int clicks;

  @BeforeEach
  void loadScene() throws Exception {
    scene = JesLoader.load("""
        scene "Widgets" {
          entity "button" { component Button2D { x: 300 y: 200 w: 100 h: 40 call: "clicked" } }
          entity "slider" { component Slider2D { x: 300 y: 400 w: 200 h: 20 min: 0 max: 1 value: 0 } }
        }
        """);
    scene.setInput(new Input());
    scene.setCamera(new Camera2D());
    scene.registerCall("clicked", props -> clicks++);
  }

  @Test
  void buttonsAreClickedWhereAMovedCameraShowsThem() {
    scene.getCamera().setPosition(150, 80);

    clickCenterOfButton();
    assertEquals(1, clicks);

    click(350, 220); // Where the button was before the camera moved.
    assertEquals(1, clicks);
  }

  @Test
  void buttonsAreClickedWhereAZoomedCameraShowsThem() {
    scene.getCamera().setPosition(150, 80);
    scene.getCamera().setZoom(1.5);

    clickCenterOfButton();

    assertEquals(1, clicks);
  }

  @Test
  void buttonsFixedToTheScreenStayClickableWhileTheCameraMoves() {
    scene.find("button").setParallax(0, 0);
    scene.getCamera().setPosition(150, 80);

    click(350, 220);

    assertEquals(1, clicks);
  }

  @Test
  void turnedAndScaledButtonsAreClickedWhereTheyAreDrawn() {
    scene.find("button").setRotationDeg(90);
    scene.find("button").setScale(2, 0.5);

    clickCenterOfButton();

    assertEquals(1, clicks);
  }

  @Test
  void slidersFollowTheMouseWhileTheCameraIsMoved() {
    scene.getCamera().setPosition(100, 50);

    click(250, 360); // A quarter along the slider, which is drawn from 200 to 400.

    assertEquals(0.25, ((Slider2D) scene.find("slider")).getValue(), 1e-9);
  }

  @Test
  void bodiesAppearUnderTheMouseWhileTheCameraIsMoved() {
    scene.addBinding("B", "spawnCircle", java.util.Map.of());
    scene.getCamera().setPosition(100, 50);
    scene.getInput().setMousePosition(20, 30);
    scene.getInput().keyDown("B");

    scene.update(0);

    PhysicsBodyEntity2D ball = (PhysicsBodyEntity2D) scene.getChildren().getLast();
    assertEquals(120, ball.getBody().getX(), 1e-9);
    assertEquals(80, ball.getBody().getY(), 1e-9);
  }

  private void clickCenterOfButton() {
    Point2D center = drawnPosition(BUTTON_WIDTH / 2.0, BUTTON_HEIGHT / 2.0);
    click(center.getX(), center.getY());
  }

  private void click(double x, double y) {
    Input input = scene.getInput();
    input.setMousePosition(x, y);
    input.mouseDown(1);
    scene.update(16);
    input.endFrame();
    input.mouseUp(1);
    scene.update(16);
    input.endFrame();
  }

  /** Draws the scene and returns where a point of the button ends up on the screen. */
  private Point2D drawnPosition(double x, double y) {
    Deque<AffineTransform> saved = new ArrayDeque<>();
    saved.push(new AffineTransform());
    AffineTransform[] button = new AffineTransform[1];
    InvocationHandler recorder = (proxy, method, args) -> {
      AffineTransform current = saved.peek();
      switch (method.getName()) {
        case "push" -> saved.push(new AffineTransform(current));
        case "pop" -> saved.pop();
        case "translate" -> current.translate((double) args[0], (double) args[1]);
        case "scale" -> current.scale((double) args[0], (double) args[1]);
        case "rotateDeg" -> current.rotate(Math.toRadians((double) args[0]));
        case "fillRect" -> {
          if ((double) args[2] == BUTTON_WIDTH && (double) args[3] == BUTTON_HEIGHT) {
            button[0] = new AffineTransform(current);
          }
        }
        default -> { }
      }
      return method.getReturnType() == double.class ? 0.0 : null;
    };
    scene.render((Blitter2D) Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[] {Blitter2D.class}, recorder), 800, 600);
    return button[0].transform(new Point2D.Double(x, y), null);
  }
}
