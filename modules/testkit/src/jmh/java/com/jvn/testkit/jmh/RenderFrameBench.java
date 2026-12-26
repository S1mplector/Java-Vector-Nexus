package com.jvn.testkit.jmh;

import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.script.VnScriptParser;
import com.jvn.core.vn.ui.VnUiActionButtonSpec;
import com.jvn.fx.vn.VnRenderer;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.canvas.Canvas;

/**
 * Measures the JavaFX thread's work for one frame of a story with a finished line of dialogue. It needs a display.
 * Painting the recorded commands on the screen is not included.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3)
@Measurement(iterations = 5)
@State(Scope.Benchmark)
public class RenderFrameBench {
  private static final int FRAMES = 200;
  private static final int WIDTH = 1280;
  private static final int HEIGHT = 720;

  /** {@code buttons} adds text box buttons, {@code missing} a character whose picture does not exist. */
  @Param({"dialogue", "buttons", "missing"})
  public String content;

  private VnRenderer renderer;
  private VnScenario scenario;
  private VnScene scene;

  /** Starts JavaFX and plays the story up to its line of dialogue. */
  @Setup(Level.Trial)
  public void setup() throws Exception {
    CountDownLatch started = new CountDownLatch(1);
    Platform.startup(started::countDown);
    started.await();
    Platform.setImplicitExit(false);
    scenario = new VnScriptParser().parseFromString("""
        @character ann "Ann"
        @charimg ann neutral missing-picture.png
        @label start
        %s
        Ann: The rain had not stopped since the morning, and {b}nobody{/b} wanted to be the first to say why.
        [end]
        """.formatted("missing".equals(content) ? "[show ann center neutral]" : ""));
    onFxThread(() -> {
      scene = new VnScene(scenario);
      scene.getState().setVariable("ui.dialogueFadeMs", 0);
      scene.onEnter();
      for (int i = 0; i < 1_000 && !scene.getState().isWaitingForInput(); i++) scene.update(50);
      if (!scene.getState().isWaitingForInput()) throw new IllegalStateException("The dialogue was not reached");
      renderer = new VnRenderer(new Canvas(WIDTH, HEIGHT).getGraphicsContext2D());
      renderer.setTextBoxButtons("buttons".equals(content) ? List.of(button("Log", 0.7), button("Save", 0.8)) : List.of());
      return null;
    });
  }

  /** Renders many frames at once, so that the switch to the JavaFX thread hardly counts. */
  @Benchmark
  @OperationsPerInvocation(FRAMES)
  public void renderFrame() throws Exception {
    onFxThread(() -> {
      for (int i = 0; i < FRAMES; i++) {
        renderer.updateAnimation(16);
        renderer.render(scene.getState(), scenario, WIDTH, HEIGHT);
      }
      return null;
    });
  }

  private static VnUiActionButtonSpec button(String label, double x) {
    return new VnUiActionButtonSpec(
        label, label, "noop", null, true, null, null, null, null, x, 0.8, 0.08, 0.15);
  }

  private static void onFxThread(Callable<Void> work) throws Exception {
    FutureTask<Void> task = new FutureTask<>(work);
    Platform.runLater(task);
    task.get();
  }
}
