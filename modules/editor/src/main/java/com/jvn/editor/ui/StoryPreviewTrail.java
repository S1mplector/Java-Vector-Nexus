package com.jvn.editor.ui;

import com.jvn.editor.ui.StoryTimelineView.Arc;
import com.jvn.editor.ui.StoryTimelineView.Link;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Project an observed preview trace onto the map. Never fill gaps with a shortest path. */
record StoryPreviewTrail(Set<String> visited, Set<Link> steps, String current) {
  static final StoryPreviewTrail EMPTY = new StoryPreviewTrail(Set.of(), Set.of(), null);

  private record Pair(String from, String to) {}

  static StoryPreviewTrail resolve(List<Arc> arcs, List<Link> links, List<String> trace) {
    if (trace.isEmpty()) return EMPTY;
    Map<String, List<Arc>> scripts = new HashMap<>();
    Set<String> names = new HashSet<>();
    Set<String> duplicates = new HashSet<>();
    for (Arc arc : arcs) {
      if (arc.name == null || arc.name.isBlank()) continue;
      if (!names.add(arc.name)) duplicates.add(arc.name);
      if (arc.script == null || arc.script.isBlank()) continue;
      scripts.computeIfAbsent(key(arc.script), k -> new ArrayList<>()).add(arc);
    }
    Map<Pair, List<Link>> connections = new HashMap<>();
    for (Link link : links) {
      connections.computeIfAbsent(new Pair(link.fromArc, link.toArc), k -> new ArrayList<>()).add(link);
    }

    Set<String> visited = new HashSet<>();
    Set<Link> steps = new HashSet<>();
    String previous = null;
    String previousLabel = "";
    String previousScript = null;
    for (String source : trace) {
      int separator = source.lastIndexOf('#');
      String script = key(separator < 0 ? source : source.substring(0, separator));
      String label = separator < 0 ? "" : source.substring(separator + 1);
      String current = identify(scripts.get(script), label, script.equals(previousScript) ? previous : null);
      if (current != null && duplicates.contains(current)) current = null;
      if (current != null) {
        visited.add(current);
        // Adjacent samples from the same arc don't prove that a self-loop ran.
        if (previous != null && !previous.equals(current)) {
          Link match = observedLink(connections.get(new Pair(previous, current)), previousLabel, label);
          if (match != null) steps.add(match);
        }
      }
      previous = current; // Unmapped and ambiguous samples both break continuity.
      previousLabel = label;
      previousScript = script;
    }
    return new StoryPreviewTrail(Set.copyOf(visited), Set.copyOf(steps), previous);
  }

  private static Link observedLink(List<Link> options, String from, String to) {
    if (options == null) return null;
    Link match = null;
    for (Link link : options) {
      if (!possible(link.fromLabel, from) || !possible(link.toLabel, to)) continue;
      if (match != null) return null;
      match = link;
    }
    // A single possible connection still requires evidence for its label constraints.
    return match != null && matches(match.fromLabel, from) && matches(match.toLabel, to) ? match : null;
  }

  private static boolean possible(String required, String observed) {
    return observed.isBlank() || matches(required, observed);
  }

  private static boolean matches(String required, String observed) {
    return required == null || required.isBlank() || required.equals(observed);
  }

  private static String identify(List<Arc> candidates, String label, String priorArc) {
    if (candidates == null) return null;
    if (candidates.size() == 1) return candidates.getFirst().name;
    if (label.isBlank()) return priorArc;
    String name = null;
    for (Arc candidate : candidates) {
      if (!label.equals(candidate.entryLabel)) continue;
      if (name != null) return null;
      name = candidate.name;
    }
    // Interior labels do not leave a known arc in a shared script.
    return name == null ? priorArc : name;
  }

  /** Maps store project-relative paths, previews often start at the scripts directory. */
  private static String key(String path) {
    String value = path.strip().replace('\\', '/');
    while (value.startsWith("./")) value = value.substring(2);
    if (value.startsWith("game/scripts/")) return value.substring("game/scripts/".length());
    if (value.startsWith("scripts/")) return value.substring("scripts/".length());
    return value;
  }
}
