package com.jvn.editor.ui;

import com.jvn.fx.vn.VnTopicMap;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Match the game's choice targets to authored links without changing the story map. */
final class StoryTopics {
  static final String OVERVIEW = "All topics";
  static final String SAVED = "Saved layout";
  record Lesson(String topic, String group, String title) {}
  private final Map<String, Lesson> targets = new LinkedHashMap<>();
  private final Map<String, Lesson> lessons = new LinkedHashMap<>();
  private final Map<String, String> hubs = new LinkedHashMap<>();
  private String filter;

  void load(File root) {
    targets.clear();
    filter = null;
    if (root == null || !new File(root, "config/ui/tutorial-topics.properties").isFile()) return;
    try {
      var map = VnTopicMap.load(root, "config/ui/tutorial-topics.properties");
      for (var branch : map.branches()) for (var group : branch.groups())
        for (var section : group.sections()) for (var lesson : section.lessons())
          targets.put(lesson.target(), new Lesson(branch.title(), group.title(), lesson.title()));
      filter = OVERVIEW;
    } catch (IOException | IllegalArgumentException ignored) {
      // Missing or invalid optional topic metadata leaves normal graph editing available.
    }
  }

  List<String> index(List<StoryTimelineView.Link> links) {
    lessons.clear();
    hubs.clear();
    for (var link : links) {
      var lesson = targets.get(link.fromLabel);
      if (lesson == null) continue;
      lessons.put(link.toArc, lesson);
      hubs.put(link.toArc, link.fromArc);
    }
    if (lessons.isEmpty()) return List.of();
    var choices = new java.util.ArrayList<String>();
    choices.add(OVERVIEW);
    targets.values().stream().filter(lessons::containsValue).map(Lesson::topic).distinct().forEach(choices::add);
    choices.add(SAVED);
    if (!choices.contains(filter)) filter = OVERVIEW;
    return choices;
  }

  String filter() { return filter; }
  void select(String value) { filter = value; }
  boolean projected() { return !lessons.isEmpty() && filter != null && !SAVED.equals(filter); }
  boolean filtered() { return projected() && !OVERVIEW.equals(filter); }
  boolean includes(String name) {
    if (!filtered()) return true;
    if (lessons.containsKey(name)) return filter.equals(lessons.get(name).topic());
    return hubs.entrySet().stream().anyMatch(e -> e.getValue().equals(name) && filter.equals(lessons.get(e.getKey()).topic()));
  }
  boolean lesson(String name) { return lessons.containsKey(name); }
  String caption(String name) { return lesson(name) ? lessons.get(name).title() : name; }
  String title(String name) {
    var lesson = lessons.get(name);
    return lesson == null ? name : lesson.title() + "   ·   " + name;
  }
  String details(String name, String fallback) {
    var lesson = lessons.get(name);
    return lesson == null ? fallback : lesson.topic() + (lesson.group().isBlank() ? "" : "  /  " + lesson.group());
  }
}
