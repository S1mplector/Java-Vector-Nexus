package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AnimationProjectPlaybackTest {
  private final AnimationProject project = new AnimationProject();

  @BeforeEach
  void setUp() {
    project.setTotalDurationMs(2000);
    project.setLoopRegion(200, 500);
    project.setPlayheadMs(495);
  }

  @Test
  void playsThroughTheLoopRegionWhenLoopingIsOff() {
    project.setLooping(false);
    assertEquals(511, project.playheadAfter(16));
    project.setPlayheadMs(1995);
    assertEquals(2000, project.playheadAfter(16));
  }

  @Test
  void wrapsInsideTheLoopRegionWhenLoopingIsOn() {
    project.setLooping(true);
    assertEquals(499, project.playheadAfter(4));
    assertEquals(200, project.playheadAfter(16));
  }

  @Test
  void wrapsTheWholeTimelineWithoutARegion() {
    project.setLooping(true);
    project.clearLoopRegion();
    assertEquals(511, project.playheadAfter(16));
    project.setPlayheadMs(1995);
    assertEquals(0, project.playheadAfter(16));
  }
}
