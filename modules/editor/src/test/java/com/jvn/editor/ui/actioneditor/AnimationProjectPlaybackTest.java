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
    assertEquals(211, project.playheadAfter(16));
  }

  @Test
  void wrapsTheWholeTimelineWithoutARegion() {
    project.setLooping(true);
    project.clearLoopRegion();
    assertEquals(511, project.playheadAfter(16));
    project.setPlayheadMs(1995);
    assertEquals(11, project.playheadAfter(16));
  }

  @Test
  void reverseStartsAtTheEndAndStopsAtZero() {
    var transport = new PreviewTransport();
    transport.setMode(PreviewTransport.Mode.REVERSE);
    project.setPlayheadMs(0);
    project.setLooping(false);
    transport.prepare(project);
    assertEquals(2000, project.getPlayheadMs());
    assertEquals(false, transport.advance(project, 1300));
    assertEquals(700, project.getPlayheadMs());
    assertEquals(true, transport.advance(project, 701));
    assertEquals(0, project.getPlayheadMs());
    project.setLooping(true);
    transport.prepare(project);
    assertEquals(500, project.getPlayheadMs());
    transport.advance(project, 905);
    assertEquals(495, project.getPlayheadMs());
  }

  @Test
  void pingPongReflectsOvershootAndKeepsItsDirectionThroughPause() {
    var transport = new PreviewTransport();
    transport.setMode(PreviewTransport.Mode.PING_PONG);
    project.setLooping(false);
    transport.prepare(project);
    transport.advance(project, 1216);
    assertEquals(489, project.getPlayheadMs());
    transport.prepare(project);
    transport.advance(project, 89);
    assertEquals(400, project.getPlayheadMs());
    transport.advance(project, 205);
    assertEquals(205, project.getPlayheadMs());
    assertEquals(false, project.isLooping());
  }
}
