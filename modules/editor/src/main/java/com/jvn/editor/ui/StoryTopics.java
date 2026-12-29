package com.jvn.editor.ui;

import com.jvn.fx.vn.VnTopicMap;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Groups the arcs of a tutorial project by topic, so that the story map can show one topic at a time. The
 * topics come from the file with which the game shows its own choice of lessons. Projects without that file
 * have no topics. The story map's file isn't changed.
 *
 * <p>Call {@link #load} for a project, then {@link #index} whenever the links change.
 */
final class StoryTopics {
  /** Choice that shows the arcs of all topics, placed automatically. */
  static final String OVERVIEW = "All topics";
  /** Choice that shows all arcs where the user has placed them. */
  static final String SAVED = "Saved layout";
  /**
   * A lesson.
   *
   * @param topic title of its topic
   * @param group title of its group within the topic
   * @param title title of the lesson
   */
  record Lesson(String topic, String group, String title) {}
  /** Lessons by the label that opens them. */
  private final Map<String, Lesson> targets = new LinkedHashMap<>();
  /** Lessons by the name of their arc. */
  private final Map<String, Lesson> lessons = new LinkedHashMap<>();
  /** Name of the arc from which a lesson is opened, by the name of the lesson's arc. */
  private final Map<String, String> hubs = new LinkedHashMap<>();
  /** Chosen topic, {@link #OVERVIEW} or {@link #SAVED}, or {@code null} without topics. */
  private String filter;

  /**
   * Reads the topics of a project. Without a valid file there are none.
   *
   * @param root folder of the project, or {@code null}
   */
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

  /**
   * Finds the arcs of the lessons. A link belongs to a lesson if it starts at the label that opens the lesson.
   *
   * @param links all links of the map
   * @return the choices for the user, or an empty list if there are no lessons
   */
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
  /** Returns whether the map places the arcs itself instead of using their saved places. */
  boolean projected() { return !lessons.isEmpty() && filter != null && !SAVED.equals(filter); }
  /** Returns whether only one topic is shown. */
  boolean filtered() { return projected() && !OVERVIEW.equals(filter); }
  /**
   * Returns whether an arc is shown. That is always the case unless one topic is chosen. Then it must be a
   * lesson of the topic or the arc from which one is opened.
   */
  boolean includes(String name) {
    if (!filtered()) return true;
    if (lessons.containsKey(name)) return filter.equals(lessons.get(name).topic());
    return hubs.entrySet().stream().anyMatch(e -> e.getValue().equals(name) && filter.equals(lessons.get(e.getKey()).topic()));
  }
  /** Returns whether an arc is a lesson. */
  boolean lesson(String name) { return lessons.containsKey(name); }
  /** Returns the title of a lesson, or the name of any other arc. */
  String caption(String name) { return lesson(name) ? lessons.get(name).title() : name; }
  /** Returns the title and name of a lesson, or the name of any other arc. */
  String title(String name) {
    var lesson = lessons.get(name);
    return lesson == null ? name : lesson.title() + "   ·   " + name;
  }
  /** Returns the topic and group of a lesson, or the fallback for any other arc. */
  String details(String name, String fallback) {
    var lesson = lessons.get(name);
    return lesson == null ? fallback : lesson.topic() + (lesson.group().isBlank() ? "" : "  /  " + lesson.group());
  }
}
