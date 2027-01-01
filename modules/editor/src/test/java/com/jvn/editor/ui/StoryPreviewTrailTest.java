package com.jvn.editor.ui;

import com.jvn.editor.ui.StoryTimelineView.Arc;
import com.jvn.editor.ui.StoryTimelineView.Link;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StoryPreviewTrailTest {
  private final Arc start = arc("Start", "scripts/story/start.vns", "begin");
  private final Arc win = arc("Win", "game/scripts/story/win.vns", "open");
  private final Arc loss = arc("Loss", "scripts/other/win.vns", "fail");
  private final Link success = link("Start", "Win", null, null);
  private final Link failure = link("Start", "Loss", null, null);
  private final List<Arc> arcs = List.of(start, win, loss);

  @Test void tracksOnlyObservedTransitionsAndSupportsRollback() {
    var links = List.of(failure, success, link("Win", "Win", null, null));
    var trace = List.of("./story/start.vns#begin", "story\\win.vns#open", "story/win.vns#inside");
    var result = StoryPreviewTrail.resolve(arcs, links, trace);
    assertEquals(Set.of("Start", "Win"), result.visited());
    assertEquals(Set.of(success), result.steps());
    assertEquals("Win", result.current());

    var back = StoryPreviewTrail.resolve(arcs, links, trace.subList(0, 1));
    assertEquals("Start", back.current());
    assertEquals(Set.of("Start"), back.visited());
    assertTrue(back.steps().isEmpty());
    assertEquals(StoryPreviewTrail.EMPTY, StoryPreviewTrail.resolve(arcs, links, List.of()));
  }

  @Test void gapsAndUnmappedSamplesNeverSuggestTransitions() {
    var trail = StoryPreviewTrail.resolve(arcs, List.of(success),
        List.of("story/start.vns", "missing.vns", "story/win.vns", "win.vns"));
    assertNull(trail.current());
    assertEquals(Set.of("Start", "Win"), trail.visited());
    assertTrue(trail.steps().isEmpty());
  }

  @Test void aSharedScriptRequiresAnEntryThenKeepsItsArcAcrossInteriorLabels() {
    Arc other = arc("Alternative", win.script, "alternate");
    var shared = List.of(win, other);
    assertNull(StoryPreviewTrail.resolve(shared, List.of(), List.of("story/win.vns")).current());
    Link edge = link("Win", "Alternative", "inside", "alternate");
    var result = StoryPreviewTrail.resolve(shared, List.of(edge),
        List.of("story/win.vns#open", "story/win.vns#inside", "story/win.vns#alternate", "story/win.vns"));
    assertEquals("Alternative", result.current());
    assertEquals(Set.of("Alternative", "Win"), result.visited());
    assertEquals(Set.of(edge), result.steps());
  }

  @Test void parallelConnectionsNeedEvidenceForTheExactTransition() {
    Link yes = link("Start", "Win", "accept", "open");
    Link no = link("Start", "Win", "decline", "open");
    var unknown = List.of("story/start.vns", "story/win.vns#open");
    var known = List.of("story/start.vns#accept", "story/win.vns#open");
    assertTrue(StoryPreviewTrail.resolve(arcs, List.of(yes, no), unknown).steps().isEmpty());
    assertTrue(StoryPreviewTrail.resolve(arcs, List.of(yes, success), unknown).steps().isEmpty());
    assertTrue(StoryPreviewTrail.resolve(arcs, List.of(no), known).steps().isEmpty());
    assertEquals(Set.of(yes), StoryPreviewTrail.resolve(arcs, List.of(yes, no), known).steps());
  }

  @Test void duplicateNamesAndEntriesAreAmbiguous() {
    var trace = List.of("story/win.vns#open");
    var sameName = List.of(win, arc("Win", "other.vns", ""));
    var sameEntry = List.of(win, arc("Other", win.script, win.entryLabel));
    assertNull(StoryPreviewTrail.resolve(sameName, List.of(), trace).current());
    assertNull(StoryPreviewTrail.resolve(sameEntry, List.of(), trace).current());
  }

  private static Arc arc(String name, String script, String entry) {
    Arc value = new Arc();
    value.name = name;
    value.script = script;
    value.entryLabel = entry;
    return value;
  }

  private static Link link(String from, String to, String exit, String entry) {
    Link value = new Link();
    value.fromArc = from;
    value.toArc = to;
    value.fromLabel = exit;
    value.toLabel = entry;
    return value;
  }
}
