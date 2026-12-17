package com.jvn.editor.ui;

import static com.jvn.editor.ui.StoryRoutes.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StoryRoutesTest {
  private StoryRoutes routes(String text) {
    var map = StoryTimelineView.parseTimelineDsl(text);
    return new StoryRoutes(map.arcs, map.links);
  }

  @Test void shortestPathRetainsTheChosenLabelsAndSkipsCycles() {
    var map = routes("""
        arc End
        arc Start tags "main, entry"
        arc Detour
        arc Bridge
        link Start:slow -> Detour
        link Start:quick -> Bridge:arrival
        link Start:other -> Bridge:elsewhere
        link Detour -> Bridge
        link Bridge -> Start
        link Bridge:leave -> End
        """);
    assertEquals("Start", map.entry());
    var route = map.analyze(PATH, map.entry(), "End");
    assertEquals(List.of("Start", "Bridge", "End"), route.names());
    assertEquals("quick", route.steps().getFirst().fromLabel);
    assertEquals("arrival", route.steps().getFirst().toLabel);
    assertEquals("leave", route.steps().getLast().fromLabel);
    assertEquals(List.of("Start", "Bridge"), map.analyze(BRANCH, "Start", null).names());
    assertEquals(List.of("Bridge"), map.analyze(MERGE, "Start", null).names());
    assertTrue(map.analyze(TRAPPED, "Start", null).names().isEmpty());
  }

  @Test void distinguishesUnreachableArcsFromReachableLoopsWithoutExits() {
    var map = routes("""
        arc Start
        arc A
        arc B
        arc Finish
        arc Island
        link Start -> A
        link Start -> Finish
        link A -> B
        link B -> A
        link Island -> Island
        link Finish -> Missing
        """);
    assertEquals("Start", map.entry());
    assertEquals(List.of("Finish"), map.analyze(END, "Start", null).names());
    assertEquals(List.of("A", "B"), map.analyze(TRAPPED, "Start", null).names());
    assertEquals(List.of("Island"), map.analyze(UNREACHABLE, "Start", null).names());
    assertEquals(List.of("Island"), map.analyze(TRAPPED, "Island", null).names());
    assertTrue(map.analyze(PATH, "Finish", "Start").names().isEmpty());
    assertEquals(List.of("Start"), map.analyze(PATH, "Start", "Start").names());
    assertTrue(routes("").analyze(PATH, null, null).names().isEmpty());
  }

  @Test void hundredWayHubRemainsNavigableWithoutChangingTheMap() {
    var source = new StringBuilder("arc Hub tags \"entry\"\n");
    for (int i = 1; i <= 100; i++) source.append("arc Lesson" + i + "\nlink Hub:open_" + i + " -> Lesson" + i + ":start\n");
    var parsed = StoryTimelineView.parseTimelineDsl(source.toString());
    String original = StoryTimelineView.serializeDsl(parsed.arcs, parsed.links);
    var map = new StoryRoutes(parsed.arcs, parsed.links);
    assertEquals(100, map.next.get("Hub").size());
    assertEquals(100, map.analyze(END, "Hub", null).names().size());
    assertEquals("open_100", map.analyze(PATH, "Hub", "Lesson100").steps().getFirst().fromLabel);
    assertEquals(original, StoryTimelineView.serializeDsl(parsed.arcs, parsed.links));
  }
}
