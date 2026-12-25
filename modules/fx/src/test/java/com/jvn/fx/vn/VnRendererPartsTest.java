package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.diagnostics.DrawCallStats;
import com.jvn.core.vn.VnAudioVisualizerConfig;
import com.jvn.core.vn.VnParticleCommand;
import com.jvn.core.vn.VnState;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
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
}
