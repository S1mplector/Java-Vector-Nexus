package com.jvn.editor;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.diagnostics.GraphicsPipeline;
import com.jvn.core.diagnostics.RenderPulseMonitor;
import com.jvn.core.vn.*;
import com.jvn.core.vn.stage.VnStagePreset;
import com.jvn.editor.ui.PreviewFramePacer;
import com.jvn.fx.vn.VnRenderer;
import java.awt.GradientPaint;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * A program that measures how fast the preview is drawn on this computer. Engine Hub starts it and shows its
 * output. It draws a small story of its own, so no project, save or setting is changed.
 *
 * <p>After 3 seconds of warming up, four scenes of 3 seconds each follow: layered expressions, crossfades
 * between 4K backgrounds with a moving camera, stage lighting with particles, and dialogue. The result is
 * printed in two lines that start with {@code [jvn-result]} and {@code [jvn-cost]}. Closing the window earlier
 * ends the program without a result.
 */
public final class RenderBenchmark extends AnimationTimer {
  /** Names of the measured scenes, in their order. */
  private static final List<String> PHASES = List.of("Layered expressions", "4K crossfades and camera",
      "Stage lighting, shadows and particles", "Dialogue and animated UI");
  /** Frames per second that the preview should reach on this computer. */
  private final int target = PreviewFramePacer.targetFpsForCurrentPipeline();
  private final PreviewFramePacer pacer = new PreviewFramePacer(target);
  private final RenderPulseMonitor monitor = new RenderPulseMonitor();
  private final Stage stage = new Stage();
  private final Canvas canvas = new Canvas(960, 540);
  private final VnRenderer renderer = new VnRenderer(canvas.getGraphicsContext2D());
  private final VnState state = new VnState();
  /** Time of each measured frame in milliseconds, without those of the warm-up. */
  private final List<Double> frames = new ArrayList<>();
  /** Times of the first and the last frame in nanoseconds, and the most memory in use in bytes. */
  private long started, previous, peakHeap;
  /** Index of the current scene, or -1 while warming up, and number of the current expression. */
  private int phase = -1, expression = -1;

  /**
   * Copies and paints the pictures into a temporary folder, starts JavaFX and opens the window. An error while
   * the window is opened ends the program with exit code 1.
   *
   * @param args not used
   * @throws IOException if the pictures can't be written
   */
  public static void main(String[] args) throws IOException {
    GraphicsPipeline.configure();
    System.setProperty("prism.verbose", "true");
    Path root = Files.createTempDirectory("jvn-benchmark-");
    root.toFile().deleteOnExit();
    for (String name : List.of("base", "eyes_neutral", "eyes_closed", "mouth_neutral", "mouth_happy")) {
      String path = "/com/jvn/editor/templates/new-project/demo-assets/Lavender_test_sprite/"
          + name.split("_")[0] + "/lavender_test_sprite_" + name + ".png";
      try (var input = RenderBenchmark.class.getResourceAsStream(path)) {
        if (input == null) throw new IOException("Missing benchmark artwork " + path);
        Files.copy(input, asset(root, name));
      }
    }
    background(root, "dusk", 0x443479, 0xffaf82);
    background(root, "night", 0x10112e, 0x3276a4);
    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    Platform.startup(() -> {
      try { new RenderBenchmark(root).start(); }
      catch (Throwable error) { error.printStackTrace(); System.exit(1); }
    });
  }

  /** Returns the file for a picture in the temporary folder, which is deleted when the program ends. */
  private static Path asset(Path root, String name) {
    Path file = root.resolve(name + ".png");
    file.toFile().deleteOnExit();
    return file;
  }

  /**
   * Paints a city at night in 3840 by 2160 pixels and saves it as PNG. The picture is always the same, so
   * results can be compared.
   *
   * @param name file name without extension
   * @param top color of the sky at the top as {@code 0xRRGGBB}
   * @param bottom color of the sky at the horizon as {@code 0xRRGGBB}
   */
  private static void background(Path root, String name, int top, int bottom) throws IOException {
    var image = new BufferedImage(3840, 2160, BufferedImage.TYPE_INT_RGB);
    var g = image.createGraphics();
    try {
      g.setPaint(new GradientPaint(0, 0, new java.awt.Color(top), 0, 1800, new java.awt.Color(bottom)));
      g.fillRect(0, 0, 3840, 2160);
      var random = new java.util.Random(21);
      g.setColor(new java.awt.Color(255, 242, 215, 180));
      for (int i = 0; i < 800; i++) g.fillOval(random.nextInt(3840), random.nextInt(1500), 5, 5);
      g.fillOval(2700, 420, 400, 400);
      for (int i = 0; i < 3840; i += 120) {
        int y = 1160 + random.nextInt(620);
        g.setColor(new java.awt.Color(0x191a38));
        g.fillRect(i, y, 120, 2160 - y);
        g.setColor(new java.awt.Color(0xffcc88));
        for (int j = y + 20; j < 2160; j += 56) if (random.nextBoolean()) g.fillRect(i + 20, j, 24, 30);
      }
    } finally { g.dispose(); }
    ImageIO.write(image, "png", asset(root, name).toFile());
  }

  /**
   * Builds the story with its character, backgrounds and light, and opens the window. Closing it stops the
   * measurement and ends JavaFX.
   *
   * @param root folder with the pictures
   */
  private RenderBenchmark(Path root) {
    renderer.setProjectRoot(root.toFile());
    var light = new VnStagePreset.Light("Key", VnStagePreset.LightType.RADIAL,
        VnStagePreset.LightLayer.CHARACTER, .3, .25, .3, .25, "#FFC985", .8, .65, .45, .4,
        false, false, false, "", List.of());
    var preset = new VnStagePreset("light", "", "night", "", null, List.of(light), List.of(), List.of());
    state.setScenario(VnScenario.builder("benchmark")
        .addBackground(new VnBackground("night", "night.png"))
        .addBackground(new VnBackground("dusk", "dusk.png"))
        .addStagePreset(preset)
        .addCharacter(VnCharacter.builder("hero").displayName("Lavender")
            .addExpression("smile", "base.png|eyes_neutral.png|mouth_happy.png")
            .addExpression("blink", "base.png|eyes_closed.png|mouth_neutral.png").build())
        .addNode(VnNode.builder(VnNodeType.DIALOGUE).dialogue(DialogueLine.builder().speakerName("Lavender")
            .text("The stars are out. We can watch the lights come on across the city from here.").build()).build()).build());
    state.setCurrentBackgroundId("night");
    state.showCharacter(CharacterPosition.CENTER, "hero", "smile");
    stage.setScene(new Scene(new StackPane(canvas)));
    stage.setTitle("JVN Render Benchmark  ·  Warming up");
    stage.setResizable(false);
    stage.setOnHidden(event -> { stop(); renderer.dispose(); Platform.exit(); });
    stage.show();
  }

  /** Draws a frame. An error ends the program with exit code 1, so that the Hub notices it. */
  @Override public void handle(long now) {
    try { draw(now); }
    catch (Throwable error) { error.printStackTrace(); stop(); System.exit(1); }
  }

  /**
   * Measures the time since the last frame, changes scene and expression when it is time, and draws the story.
   * Frames that come faster than the wanted rate are left out. After 15 seconds, the result is printed and the
   * window closed.
   *
   * @param now time of the frame in nanoseconds
   */
  private void draw(long now) {
    var frame = pacer.next(now);
    if (!frame.render()) return;
    if (started == 0) started = now;
    long ms = (now - started) / 1_000_000;
    if (phase >= 0) {
      frames.add((now - previous) / 1e6);
      var runtime = Runtime.getRuntime();
      peakHeap = Math.max(peakHeap, runtime.totalMemory() - runtime.freeMemory());
      monitor.frame(now, target);
    }
    previous = now;
    int next = (int) Math.min(PHASES.size(), ms / 3000) - 1;
    if (ms >= 15000) {
      System.out.println(measure(frames, target, peakHeap));
      stage.close();
      return;
    }
    if (next != phase) {
      phase = next;
      String title = (phase + 1) + "/4   " + PHASES.get(phase);
      stage.setTitle("JVN Render Benchmark  ·  " + title);
      System.out.println("[jvn-workload] " + title);
      if (phase == 2) {
        state.clearActiveTransition();
        state.setActiveStagePresetId("light");
        state.setActiveParticleCommand(VnParticleCommand.start(VnParticleCommand.Preset.FIREFLIES));
        canvas.setEffect(new DropShadow());
      }
    }
    int tick = (int) (ms / 600);
    if (tick != expression) {
      expression = tick;
      state.setCharacterExpression("hero", tick % 2 == 0 ? "smile" : "blink", 230);
      if (phase == -1 || phase == 1) {
        state.setActiveTransition(VnTransition.builder(VnTransition.TransitionType.CROSSFADE).durationMs(590).build());
        state.setCurrentBackgroundId(tick % 2 == 0 ? "dusk" : "night");
      } else state.clearActiveTransition();
    }
    state.updateCharacterAnimations(frame.deltaMs());
    state.setTextRevealProgress(phase == 3 ? (int) (ms % 1500 / 18) : 90);
    renderer.updateAnimation(frame.deltaMs());
    var gc = canvas.getGraphicsContext2D();
    gc.save();
    if (phase == 1) {
      gc.translate(-40 + 36 * Math.sin(ms / 350.0), -20);
      gc.scale(1.09, 1.09);
    }
    renderer.render(state, state.getScenario(), 960, 540);
    gc.restore();
  }

  /**
   * Summarizes the measured frames as text.
   *
   * @param milliseconds time of each frame; must not be empty
   * @param target wanted frames per second. A frame counts as a spike if it takes more than one and a half
   *     times as long as it should.
   * @param peakBytes most memory that was in use
   * @return two lines. The value {@code 1% low} is the frame rate of the slowest hundredth of the frames, and
   *     missed intervals are frames that could have been shown in the time that slow ones took.
   */
  static String measure(List<Double> milliseconds, int target, long peakBytes) {
    var sorted = milliseconds.stream().mapToDouble(Double::doubleValue).sorted().toArray();
    var stats = java.util.Arrays.stream(sorted).summaryStatistics();
    int slowest = (int) Math.ceil(sorted.length * .01);
    double slow = java.util.Arrays.stream(sorted, sorted.length - slowest, sorted.length).average().orElseThrow();
    long spikes = milliseconds.stream().filter(t -> t > 1500.0 / target).count();
    long drops = milliseconds.stream().mapToLong(t -> Math.max(0, Math.round(t * target / 1000) - 1)).sum();
    return String.format(Locale.ROOT, "[jvn-result] %.1f FPS   ·   1%% low %.1f   ·   mean %.2f ms   ·   P95 %.2f ms   ·   worst %.1f ms%n"
        + "[jvn-cost] %d spikes   ·   ~%d missed intervals at %d FPS   ·   peak heap %d MiB",
        1000 / stats.getAverage(), 1000 / slow, stats.getAverage(), sorted[(int) Math.ceil(sorted.length * .95) - 1],
        stats.getMax(), spikes, drops, target, peakBytes >> 20);
  }
}
