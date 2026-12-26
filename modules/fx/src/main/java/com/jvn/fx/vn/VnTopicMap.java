package com.jvn.fx.vn;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.AssetType;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.vn.VnNode;
import com.jvn.core.vn.VnNodeType;
import com.jvn.core.vn.VnScene;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The contents of a choice map: branches with groups, sections and lessons. A target is the label that the
 * story continues at; it is empty if the entry can't be chosen itself.
 *
 * @param title title of the map
 * @param portrait image shown with it; empty for none
 * @param startGroup group shown first; empty for none
 * @param branches the branches, unmodifiable
 */
public record VnTopicMap(String title, String portrait, String startGroup, List<Branch> branches) {
  static final String VARIABLE = "ui.topicMap";
  /**
   * A main direction of the map.
   *
   * @param target label it leads to
   * @param title title
   * @param icon image; empty for none
   * @param color color; empty for the default
   * @param groups its groups
   */
  public record Branch(String target, String title, String icon, String color, List<Group> groups) {}
  /**
   * A group of sections.
   *
   * @param target label it leads to; empty for lessons directly below the branch
   * @param title title
   * @param sections its sections
   */
  public record Group(String target, String title, List<Section> sections) {}
  /**
   * A list of lessons.
   *
   * @param target label it leads to; empty for lessons directly below the group
   * @param title title
   * @param lessons its lessons
   */
  public record Section(String target, String title, List<Lesson> lessons) {}
  /**
   * One entry to choose.
   *
   * @param target label it leads to
   * @param title title
   * @param icon image; empty for none
   * @param completedFlag story variable that is {@code true} once the lesson is done
   */
  public record Lesson(String target, String title, String icon, String completedFlag) {
    boolean completed(VnScene scene) {
      return Boolean.TRUE.equals(scene.getState().getVariable(completedFlag));
    }
  }

  /**
   * Loads a map.
   *
   * @param root project folder, or {@code null} for the game's assets
   * @param path path within the config assets
   * @throws IOException if the file is missing or can't be read
   */
  public static VnTopicMap load(File root, String path) throws IOException {
    Properties data = new Properties();
    try (var reader = new InputStreamReader(assets(root).open(AssetType.CONFIG, path), StandardCharsets.UTF_8)) {
      data.load(reader);
    }
    List<Branch> branches = new ArrayList<>();
    for (String route : keys(data, "branches")) {
      List<Group> groups = new ArrayList<>();
      List<Lesson> direct = lessons(data, route);
      if (!direct.isEmpty()) groups.add(new Group("", "", List.of(new Section("", "", direct))));
      for (String group : keys(data, route + ".groups")) {
        List<Section> sections = new ArrayList<>();
        var directLessons = lessons(data, group);
        if (!directLessons.isEmpty()) sections.add(new Section("", "", directLessons));
        for (String id : keys(data, group + ".sections")) {
          sections.add(new Section(id, title(data, id), lessons(data, id)));
        }
        groups.add(new Group(group, title(data, group), List.copyOf(sections)));
      }
      branches.add(new Branch(route, title(data, route), data.getProperty(route + ".icon", ""),
          data.getProperty(route + ".color", ""), List.copyOf(groups)));
    }
    return new VnTopicMap(title(data, "map"), data.getProperty("map.portrait", ""),
        data.getProperty("map.startGroup", ""), List.copyOf(branches));
  }

  private static List<Lesson> lessons(Properties data, String route) {
    return keys(data, route + ".lessons").stream().map(target ->
        new Lesson(target, title(data, target), data.getProperty(target + ".icon", ""),
            data.getProperty(target + ".completed", ""))).toList();
  }

  static AssetCatalog assets(File root) {
    return root == null ? new AssetCatalog() : new AssetCatalog(new FilesystemAssetManager(root.toPath()));
  }

  static int choiceIndex(VnNode node, String target) {
    if (node == null || node.getType() != VnNodeType.CHOICE) return -1;
    for (int i = 0; i < node.getChoices().size(); i++) {
      var choice = node.getChoices().get(i);
      if (choice.isEnabled() && target.equals(choice.getTargetLabel())) return i;
    }
    return -1;
  }

  static boolean open(VnScene scene, String... targets) {
    var route = java.util.Arrays.stream(targets)
        .filter(id -> id != null && !id.isBlank()).toList();
    int start = route.size() - 1;
    while (start >= 0 && choiceIndex(scene.getState().getCurrentNode(), route.get(start)) < 0) start--;
    if (start < 0) {
      if (!select(scene, "topics")) return false;
      start = 0;
    }
    for (int i = start; i < route.size(); i++) {
      if (!select(scene, route.get(i))) return false;
    }
    return true;
  }

  private static boolean select(VnScene scene, String target) {
    VnNode node = scene.getState().getCurrentNode();
    int index = choiceIndex(node, target);
    if (index < 0) return false;
    scene.selectChoice(index);
    return scene.getState().getCurrentNode() != node;
  }

  private static String title(Properties data, String key) {
    return data.getProperty(key + ".title", key);
  }

  private static List<String> keys(Properties data, String key) {
    return java.util.Arrays.stream(data.getProperty(key, "").split(","))
        .map(String::strip).filter(value -> !value.isEmpty()).distinct().toList();
  }
}
