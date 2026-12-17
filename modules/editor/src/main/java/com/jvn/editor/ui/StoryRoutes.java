package com.jvn.editor.ui;

import com.jvn.editor.ui.StoryTimelineView.Arc;
import com.jvn.editor.ui.StoryTimelineView.Link;
import java.util.*;
import org.jspecify.annotations.Nullable;

/** Directed reachability in the authored map. Script conditions are intentionally outside this model. */
final class StoryRoutes {
  enum Mode {
    PATH("Shortest path"), BRANCH("Branches"), MERGE("Merges"), END("Map ends"),
    UNREACHABLE("Unreachable"), TRAPPED("No path to an end");

    final String title;
    Mode(String title) { this.title = title; }
    @Override public String toString() { return title; }
  }

  final Map<String, Arc> nodes = new LinkedHashMap<>();
  final Map<String, List<Link>> next = new LinkedHashMap<>();
  final Map<String, List<Link>> previous = new LinkedHashMap<>();
  private final Set<String> canEnd = new HashSet<>();

  StoryRoutes(List<Arc> arcs, List<Link> links) {
    for (Arc arc : arcs) {
      if (arc.name == null || arc.name.isBlank()) continue;
      nodes.putIfAbsent(arc.name, arc);
      next.put(arc.name, new ArrayList<>());
      previous.put(arc.name, new ArrayList<>());
    }
    for (Link link : links) {
      if (!nodes.containsKey(link.fromArc) || !nodes.containsKey(link.toArc)) continue;
      next.get(link.fromArc).add(link);
      previous.get(link.toArc).add(link);
    }
    var queue = new ArrayDeque<String>();
    for (String name : nodes.keySet()) {
      if (next.get(name).isEmpty()) queue.add(name);
    }
    while (!queue.isEmpty()) {
      String name = queue.remove();
      if (canEnd.add(name)) for (Link in : previous.get(name)) queue.add(in.fromArc);
    }
  }

  @Nullable String entry() {
    for (Arc arc : nodes.values()) {
      if (arc.tags != null && Arrays.stream(arc.tags.split(",")).anyMatch(tag -> tag.strip().equalsIgnoreCase("entry")))
        return arc.name;
    }
    return nodes.isEmpty() ? null : nodes.keySet().iterator().next();
  }

  record Result(List<String> names, List<Link> steps) {}

  Result analyze(Mode mode, @Nullable String start, @Nullable String target) {
    if (start == null || !nodes.containsKey(start)) return new Result(List.of(), List.of());
    // Retain the actual predecessor link so parallel choices keep their labels.
    Map<String, Link> via = new HashMap<>();
    var queue = new ArrayDeque<String>();
    queue.add(start);
    via.put(start, null);
    while (!queue.isEmpty()) {
      for (Link link : next.get(queue.remove())) {
        if (via.containsKey(link.toArc)) continue;
        via.put(link.toArc, link);
        queue.add(link.toArc);
      }
    }
    if (mode == Mode.PATH) {
      if (target == null || !via.containsKey(target)) return new Result(List.of(), List.of());
      var path = new ArrayDeque<String>();
      var steps = new ArrayDeque<Link>();
      path.add(target);
      for (Link step = via.get(target); step != null; step = via.get(step.fromArc)) {
        steps.addFirst(step);
        path.addFirst(step.fromArc);
      }
      return new Result(List.copyOf(path), List.copyOf(steps));
    }
    return new Result(nodes.keySet().stream().filter(name -> switch (mode) {
      case BRANCH -> next.get(name).size() > 1;
      case MERGE -> previous.get(name).size() > 1;
      case END -> next.get(name).isEmpty();
      case UNREACHABLE -> !via.containsKey(name);
      case TRAPPED -> via.containsKey(name) && !canEnd.contains(name);
      case PATH -> false;
    }).toList(), List.of());
  }
}
