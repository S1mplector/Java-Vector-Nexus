package com.jvn.core.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AudioMixTest {
  @Test
  void clampsGainsAndCombinesMasterWithChannels() {
    AudioMix mix = new AudioMix();
    mix.setMasterVolume(0.5f);
    mix.setBgmVolume(0.4f);
    mix.setSfxVolume(2f);
    mix.setVoiceVolume(Float.NaN);

    assertEquals(0.2, mix.effective(AudioChannel.BGM), 0.00001);
    assertEquals(0.5, mix.effective(AudioChannel.SFX), 0.00001);
    assertEquals(0.0, mix.effective(AudioChannel.VOICE), 0.00001);
  }

  @Test
  void crossfadeHasSoftEndpointsAndConstantPower() {
    assertEquals(0.0, AudioMix.fadeGain(0.0));
    assertEquals(1.0, AudioMix.fadeGain(1.0));
    assertEquals(0.0, AudioMix.fadeGain(0.01), 0.0005);
    for (int i = 1; i <= 100; ++i) {
      double t = i / 100.0;
      double a = AudioMix.fadeGain(t);
      double b = AudioMix.fadeGain(1.0 - t);
      assertEquals(1, a * a + b * b, 1e-9);
      assertTrue(a >= AudioMix.fadeGain(t - 0.01));
    }
  }

  @Test
  void mutePreservesConfiguredGains() {
    AudioMix mix = new AudioMix();
    mix.setBgmVolume(0.35f);
    mix.setMuted(true);
    assertEquals(0.0, mix.effective(AudioChannel.BGM));

    mix.setMuted(false);
    assertEquals(0.35, mix.effective(AudioChannel.BGM), 0.00001);
  }
}
