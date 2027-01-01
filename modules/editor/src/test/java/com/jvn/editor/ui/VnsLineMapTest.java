package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class VnsLineMapTest {
  private final VnsLineMap map = new VnsLineMap();
  private final TreeSet<Integer> stops = new TreeSet<>(List.of(1, 3, 6));
  private final TreeSet<Integer> bookmarks = new TreeSet<>(List.of(0, 2, 5));

  @Test void insertingAndDeletingWholeLinesKeepsStopsOnTheSameCommands() {
    map.change(3, 0, "", "# note\n\n", stops, bookmarks);
    assertEquals(List.of(1, 5, 8), List.copyOf(stops));
    assertEquals(List.of(0, 4, 7), List.copyOf(bookmarks));
    assertEquals(5, map.editorLine(3));
    map.change(5, 0, "A: removed\n", "", stops, bookmarks);
    assertEquals(List.of(1, 7), List.copyOf(stops));
    assertEquals(List.of(0, 6), List.copyOf(bookmarks));
    assertEquals(-1, map.editorLine(3));
    assertEquals(7, map.editorLine(6));
    assertTrue(map.modified());
    map.applied();
    assertFalse(map.modified());
    assertEquals(6, map.editorLine(6));
  }

  @Test void splittingMidLineRetainsTheFirstHalfAndShiftsLaterMarkers() {
    map.change(3, 4, "", "\n", stops, bookmarks);
    map.change(6, 1, "abc", "d", stops, bookmarks);
    assertEquals(List.of(1, 3, 7), List.copyOf(stops));
    assertEquals(3, map.editorLine(3));
    assertEquals(7, map.editorLine(6));
  }

  @Test void replacingTheBufferKeepsTheUnchangedTail() {
    map.change(1, 0, "start\nA\nB\nC", "start\nA\n# cue\nB\nC", stops, bookmarks);
    assertEquals(1, map.editorLine(1));
    assertEquals(4, map.editorLine(3));
  }

  @Test void aNewLineByTheSameSpeakerDoesNotStealABreakpoint() {
    map.change(1, 0, "# story\nA: First\nA: Second",
        "# story\nA: First\nA: New\nA: Second", stops, bookmarks);
    assertEquals(4, map.editorLine(3));
    assertTrue(stops.contains(4));
    assertTrue(bookmarks.contains(3));
  }

  @Test void nestedReturnsAreRelativeToTheCallAfterEditing() {
    var old = new VnScenarioBuilder("story")
        .sourceLocation("main.vns", 1).call("outer").end()
        .label("outer").sourceLocation("main.vns", 4).call("inner").returnFromCall()
        .label("inner").sourceLocation("chapter.vns", 2).dialogue("A", "Inside").returnFromCall().build();
    var scene = new VnScene(old);
    scene.onEnter();
    assertEquals(List.of(1, 3), scene.getState().getCallStackSnapshot());
    var next = new VnScenarioBuilder("story")
        .sourceLocation("main.vns", 1).call("outer")
        .sourceLocation("main.vns", 2).dialogue("A", "New").end()
        .label("outer").sourceLocation("main.vns", 5).call("inner").returnFromCall()
        .label("inner").sourceLocation("chapter.vns", 2).dialogue("A", "Inside").returnFromCall().build();
    map.change(2, 0, "", "A: New\n", stops, bookmarks);
    var point = VnsReloadPosition.locate(scene, next, "main.vns", map);
    assertEquals(5, point.index());
    assertEquals(List.of(1, 4), point.returns());
  }

  @Test void deletedLineFallsBackToLabel() {
    var scene = new VnScene(new VnScenarioBuilder("story").label("start")
        .sourceLine(1).dialogue("A", "First").sourceLine(2).dialogue("A", "Second").build());
    scene.onEnter();
    scene.advance();
    map.change(2, 0, "A: Second\n", "", stops, bookmarks);
    assertEquals(0, VnsReloadPosition.locate(scene, scene.getScenario(), "main.vns", map).index());
  }
}
