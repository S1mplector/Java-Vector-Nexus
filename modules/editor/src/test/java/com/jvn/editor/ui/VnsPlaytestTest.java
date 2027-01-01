package com.jvn.editor.ui;

import com.jvn.core.vn.Choice;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.VnRouteExplorer;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VnsPlaytestTest {
  private final VnsPlaytest play = new VnsPlaytest();
  private final List<List<String>> traces = new ArrayList<>();

  private VnScene scene(VnScenario story) {
    var scene = new VnScene(story);
    scene.setInterop(new DefaultVnInterop());
    scene.getState().setSourceScriptName("story.vns");
    play.setTrailListener(traces::add);
    play.attach(scene);
    return scene;
  }

  private static Choice left() {
    return Choice.builder().text("Left").targetLabel("left").condition("score > 0").build();
  }

  private static Choice right() {
    return Choice.builder().text("Right").targetLabel("right").build();
  }

  private static VnScenario story(int score, Choice... options) {
    return new VnScenarioBuilder("branch")
        .label("start").external("var", "set score " + score)
        .dialogue("A", "Where?").choice(options)
        .label("left").external("var", "inc score 2").jump("meeting")
        .label("right").external("var", "inc score 7")
        .label("meeting").sourceLine(14).dialogue("B", "Here").sourceLine(15).end().build();
  }

  private void recordLeft() {
    var first = scene(story(1, left(), right()));
    play.record();
    first.onEnter();
    first.advance();
    first.selectChoice(0);
    play.publishTrail();
    play.stop("Done");
    play.reset();
  }

  @Test void runToCursorPreservesOnlyExecutedCommandsAndMapReportsExactlyThoseLabels() {
    var story = story(1, left(), right());
    var scene = scene(story);
    play.seek(scene, story.getLabelIndex("meeting"));
    scene.onEnter();
    play.tick(scene);
    play.tick(scene);
    assertFalse(scene.isPausedAtBreakpoint());
    scene.selectChoice(1);
    assertTrue(scene.isPausedAtBreakpoint());
    assertFalse(play.busy());
    assertEquals(8, ((Number) scene.getState().getVariable("score")).intValue());
    play.publishTrail();
    assertEquals(List.of("story.vns#start", "story.vns#right", "story.vns#meeting"), traces.getLast());
    assertTrue(VnRouteExplorer.report(story).contains("Choices [2] → End at line 15 (meeting)"));
    scene.resumeBreakpoint(false);
    assertEquals("Here", scene.getState().getCurrentNode().getDialogue().getText());
  }

  @Test void replaySurvivesReorderingAndRebuildsIdenticalTrail() {
    recordLeft();
    var scene = scene(story(1, right(), left()));
    play.replay();
    scene.onEnter();
    play.tick(scene);
    play.tick(scene);
    play.publishTrail();
    assertEquals(traces.getFirst(), traces.getLast());
    assertEquals(3, ((Number) scene.getState().getVariable("score")).intValue());
    assertFalse(play.busy());
    assertEquals("Replayed 1 choice.", play.status());
  }

  @Test void replayTracksReorderedInlineMenuBodiesWithoutExposingGeneratedLabels() throws Exception {
    var parser = new com.jvn.core.vn.script.VnScriptParser();
    String start = "@scenario branch\n@label door\n[menu]\n";
    String take = "> Take key\n  [set key 1]\n";
    String leave = "> Leave key\n  [set key 0]\n";
    String end = "[/menu]\n[end]\n";
    var first = scene(parser.parseFromString(start + take + leave + end));
    play.record();
    first.onEnter();
    first.selectChoice(0);
    play.stop("Done");
    play.reset();
    var edited = scene(parser.parseFromString(start + leave + take + end));
    play.replay();
    edited.onEnter();
    play.tick(edited);
    play.publishTrail();
    assertEquals("Replayed 1 choice.", play.status());
    assertEquals(1, ((Number) edited.getState().getVariable("key")).intValue());
    assertEquals(List.of("story.vns#door"), traces.getLast());
  }

  @Test void replayDoesNotGuessIfTheStoryChanges() {
    recordLeft();
    for (var story : List.of(story(0, left(), right()), story(1, right()), story(1, left(), left()))) {
      var scene = scene(story);
      play.replay();
      scene.onEnter();
      play.tick(scene);
      play.tick(scene);
      assertFalse(play.busy());
      assertEquals(2, scene.getState().getCurrentNodeIndex());
      assertTrue(play.status().contains("Left"));
      play.reset();
    }
  }

  @Test void rejectedInputDoesNotRecordAndRollbackStartsANewTrail() {
    var scene = scene(story(0, left(), right()));
    play.record();
    scene.onEnter();
    scene.advance();
    scene.selectChoice(0);
    assertFalse(play.hasRecording());
    scene.selectChoice(1);
    assertTrue(play.hasRecording());
    assertTrue(scene.rollback());
    assertFalse(play.busy());
    play.publishTrail();
    assertEquals(List.of("story.vns#start"), traces.getLast());
  }

  @Test void breakpointsTakePrecedenceAndSkippedTargetDoesNotFabricateState() {
    var story = story(1, left(), right());
    var scene = scene(story);
    scene.setBreakpointPredicate(line -> line == 14);
    play.seek(scene, story.getLabelIndex("left"));
    scene.onEnter();
    play.tick(scene);
    scene.selectChoice(1);
    play.tick(scene);
    assertTrue(scene.isPausedAtBreakpoint());
    assertTrue(play.busy());
    scene.resumeBreakpoint(false);
    play.tick(scene);
    play.tick(scene);
    assertEquals("Route ended before the cursor.", play.status());
  }

  @Test void seeksStopOnCommandLoopsEvenWithoutSourceLines() {
    var story = new VnScenarioBuilder("loop").label("again").jump("again").end().build();
    var scene = scene(story);
    play.seek(scene, 1);
    scene.onEnter();
    for (int i = 0; i < 30 && play.busy(); i++) scene.update(16);
    assertFalse(play.busy());
    assertTrue(scene.isPausedAtBreakpoint());
    assertTrue(play.status().contains("step limit"));
  }
}
