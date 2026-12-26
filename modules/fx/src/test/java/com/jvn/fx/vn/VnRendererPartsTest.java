package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.VnAudioVisualizerConfig;
import com.jvn.core.vn.VnErrorOverlay;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.ui.VnOverlayButtonSpec;
import com.jvn.core.vn.ui.VnOverlayScreenSpec;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.ui.FxTextMetrics;
import java.util.List;
import javafx.scene.canvas.Canvas;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class VnRendererPartsTest {
  @Test
  void visualizerSettingsUseStoryVariablesAndIgnoreInvalidOnes() {
    VnState state = new VnState();
    assertFalse(VnAudioVisualizer.Settings.from(null).enabled());
    assertFalse(VnAudioVisualizer.Settings.from(state).enabled());

    state.setVariable(VnAudioVisualizerConfig.VAR_ENABLED, "true");
    state.setVariable(VnAudioVisualizerConfig.VAR_Z, "7");
    state.setVariable(VnAudioVisualizerConfig.VAR_GLOW, false);
    state.setVariable(VnAudioVisualizerConfig.VAR_ALPHA, "bright");
    var settings = VnAudioVisualizer.Settings.from(state);

    assertTrue(settings.enabled());
    assertEquals(7, settings.zIndex());
    assertFalse(settings.glow());
    assertEquals(VnAudioVisualizerConfig.DEFAULT_ALPHA, settings.alpha());
    assertEquals(VnAudioVisualizerConfig.DEFAULT_BARS, settings.bars());
  }

  @Test
  void particlesUseTheCommandLayerUntilReset() throws Exception {
    FxToolkit.runFx(() -> {
      var particles = new VnParticleLayer(new Canvas(64, 36).getGraphicsContext2D(), new DrawCallStats());
      VnState state = new VnState();
      assertFalse(particles.prepare(state, 64, 36, false));

      state.setActiveParticleCommand(VnParticleCommand.start(VnParticleCommand.Preset.SNOW, 0.5f, 5));
      assertTrue(particles.prepare(state, 64, 36, false));
      assertEquals(5, particles.layer());

      particles.reset();
      state.setActiveParticleCommand(null);
      assertFalse(particles.prepare(state, 64, 36, false));
    });
  }

  @Test
  void modalOverlayScreensBlockTheButtonsBehindThem() throws Exception {
    FxToolkit.runFx(() -> {
      var overlays = new VnOverlayRenderer(new Canvas().getGraphicsContext2D(), new FxTextMetrics(), path -> null, text -> text);
      VnState state = new VnState();
      state.showOverlayScreen(screen("back", 0.0, false));
      assertEquals("back", overlays.hoveredButton(state, 400, 200, 50, 50).screenId());
      assertNull(overlays.hoveredButton(state, 400, 200, 390, 190));

      state.showOverlayScreen(screen("front", 0.5, true));
      assertEquals("front", overlays.hoveredButton(state, 400, 200, 250, 50).screenId());
      assertNull(overlays.hoveredButton(state, 400, 200, 50, 50));
    });
  }

  @Test
  void errorScreenReportsTheHoveredButton() throws Exception {
    FxToolkit.runFx(() -> {
      var errors = new VnErrorScreen(new Canvas(800, 600).getGraphicsContext2D(), new FxTextMetrics());
      var error = VnErrorOverlay.compilationError("start.vns", 3, "Broken");
      // The buttons are right-aligned: 164 wide, 13.1 apart, ending at x=764.
      assertEquals(0, errors.render(error, 800, 600, 260, 550));
      assertEquals(1, errors.render(error, 800, 600, 510, 550));
      assertEquals(2, errors.render(error, 800, 600, 690, 550));
      assertEquals(-1, errors.render(error, 800, 600, 10, 10));
      assertEquals(-1, errors.render(null, 800, 600, 510, 550));
    });
  }

  private static VnOverlayScreenSpec screen(String id, double x, boolean modal) {
    return new VnOverlayScreenSpec(id, id, "", x, 0, 0.5, 1, modal, false, false, false, 0, null, null, null,
        List.of(new VnOverlayButtonSpec("ok", id, "OK", "noop", "", true, 0, 0, 0.8, 0.5, null)));
  }

  @Test
  void formattingTagsAreNotReadAloud() throws Exception {
    FxToolkit.runFx(() -> {
      VnRenderer renderer = new VnRenderer(new Canvas(64, 36).getGraphicsContext2D());
      DialogueLine line = DialogueLine.builder().speakerName("Ada").text("{color=#FF0000}Stop{/color}!{w=0.5} Now.").build();
      assertEquals("Ada. Stop! Now.", renderer.spokenText(line));
    });
  }
}
