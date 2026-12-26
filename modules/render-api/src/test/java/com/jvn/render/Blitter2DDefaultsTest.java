package com.jvn.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.math.Aabb2;
import com.jvn.core.math.Capsule2;
import com.jvn.core.math.Circle;
import com.jvn.core.math.Rect;
import com.jvn.core.scene2d.Blitter2D;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Checks the drawing helpers that every backend inherits from {@link Blitter2D}. */
class Blitter2DDefaultsTest {
  private final List<String> calls = new ArrayList<>();

  /** Runs the interface's own default methods and records the calls they make to the backend. */
  private final Blitter2D blitter = (Blitter2D) Proxy.newProxyInstance(
      Blitter2D.class.getClassLoader(), new Class<?>[] {Blitter2D.class}, (proxy, method, args) -> {
        if (method.isDefault() && !method.getName().equals("setStrokeCap")) {
          return InvocationHandler.invokeDefault(proxy, method, args);
        }
        calls.add(method.getName() + Arrays.toString(args == null ? new Object[0] : args));
        return method.getReturnType() == double.class ? 30.0 : null;
      });

  @Test
  void shapesAreFilledWithTheMatchingPrimitive() {
    blitter.fillShape(new Rect(1, 2, 3, 4));
    blitter.fillShape(new Aabb2(1, 2, 4, 6));
    blitter.fillShape(new Circle(5, 6, 7));
    blitter.fillShape(null);

    assertEquals(List.of(
        "fillRect[1.0, 2.0, 3.0, 4.0]",
        "fillRect[1.0, 2.0, 3.0, 4.0]",
        "fillCircle[5.0, 6.0, 7.0]"), calls);
  }

  @Test
  void shapesAreStrokedWithTheMatchingPrimitive() {
    blitter.strokeShape(new Rect(1, 2, 3, 4));
    blitter.strokeShape(new Aabb2(1, 2, 4, 6));
    blitter.strokeShape(new Circle(5, 6, 7));

    assertEquals(List.of(
        "strokeRect[1.0, 2.0, 3.0, 4.0]",
        "strokeRect[1.0, 2.0, 3.0, 4.0]",
        "strokeCircle[5.0, 6.0, 7.0]"), calls);
  }

  @Test
  void filledCapsuleIsARoundLineThatRestoresTheState() {
    blitter.fillShape(new Capsule2(1, 2, 11, 2, 3));

    assertEquals(List.of(
        "push[]", "setStrokeWidth[6.0]", "setStrokeCap[round]", "drawLine[1.0, 2.0, 11.0, 2.0]", "pop[]"), calls);
  }

  @Test
  void measuringTextRestoresTheFont() {
    assertEquals(30.0, blitter.measureTextMetrics("Hello", "Serif", 10, true).width());

    assertEquals(List.of(
        "push[]", "setFont[Serif, 10.0, true]", "measureTextWidth[Hello, 10.0, true]", "pop[]"), calls);
  }

  @Test
  void firstUsableFontIsChosen() {
    assertEquals("Lora", blitter.resolveFontFamily(Arrays.asList(null, " ", "Lora", "Arial")));
    assertEquals("SansSerif", blitter.resolveFontFamily(List.of()));
  }
}
