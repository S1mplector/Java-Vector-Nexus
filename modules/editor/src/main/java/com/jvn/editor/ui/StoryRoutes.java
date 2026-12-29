package com.jvn.editor.ui;

import com.jvn.editor.ui.StoryTimelineView.Arc;
import com.jvn.editor.ui.StoryTimelineView.Link;
import java.util.*;
import org.jspecify.annotations.Nullable;

/**
 * Finds paths and dead ends in the story map. It only follows the links that are drawn in the map. Whether a
 * script really allows a way, for example because of a condition, isn't checked.
 *
 * <p>An instance describes the map at the time it was created.
 */
final class StoryRoutes {
  /**
   * What {@link #analyze} looks for: the shortest path to an arc, arcs with several outgoing or incoming links,
   * arcs without outgoing ones, arcs that can't be reached from the start, and arcs that can be reached but
   * from which no end can be.
   */
  enum Mode {
    PATH("Shortest path"), BRANCH("Branches"), MERGE("Merges"), END("Map ends"),
    UNREACHABLE("Unreachable"), TRAPPED("No path to an end");

    final String title;
    Mode(String title) { this.title = title; }
    @Override public String toString() { return title; }
  }

  /** Arcs by name, in the order of the map. */
  final Map<String, Arc> nodes = new LinkedHashMap<>();
  /** Outgoing links by the name of the arc. */
  final Map<String, List<Link>> next = new LinkedHashMap<>();
  /** Incoming links by the name of the arc. */
  final Map<String, List<Link>> previous = new LinkedHashMap<>();
  /** Arcs from which an arc without outgoing links can be reached. */
  private final Set<String> canEnd = new HashSet<>();

  /**
   * Reads the map. Arcs without a name are left out, and so are links to arcs that don't exist. If two arcs
   * have the same name, the first one counts.
   */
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

  /**
   * Returns the name of the first arc with the tag {@code entry}, or else of the first arc. {@code null} means
   * that there are none.
   */
  @Nullable String entry() {
    for (Arc arc : nodes.values()) {
      if (arc.tags != null && Arrays.stream(arc.tags.split(",")).anyMatch(tag -> tag.strip().equalsIgnoreCase("entry")))
        return arc.name;
    }
    return nodes.isEmpty() ? null : nodes.keySet().iterator().next();
  }

  /**
   * The result of an analysis.
   *
   * @param names names of the arcs, for a path from its start to its destination
   * @param steps links of the path, one less than the arcs. It is empty for other results.
   */
  record Result(List<String> names, List<Link> steps) {}

  /**
   * Analyzes the map.
   *
   * @param mode what to look for
   * @param start arc where the story starts. Without a valid one, the result is empty for every mode.
   * @param target destination of the path; other modes ignore it
   * @return the arcs, which are none if there is no path
   */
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
