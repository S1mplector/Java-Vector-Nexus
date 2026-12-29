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
 * <p>A map replaces a chain of choice menus by one overview, see {@link VnTopicMapView}. The script still
 * contains the menus. Choosing a lesson selects the matching choices one after another, so the story ends up in
 * the same place as if the player had gone through them.
 *
 * <p>Maps are properties files. Lists are separated by commas, and the names in them are the labels of the
 * script:
 * <ul>
 * <li>{@code map.title}, {@code map.portrait} and {@code map.startGroup} describe the map</li>
 * <li>{@code branches} lists the branches</li>
 * <li>{@code <label>.title}, {@code .icon} and {@code .color} describe an entry</li>
 * <li>{@code <label>.groups}, {@code .sections} and {@code .lessons} list what is below it. Levels can be left
 * out, so a branch can contain lessons directly.</li>
 * <li>{@code <label>.completed} names the variable that marks a lesson as done</li>
 * </ul>
 *
 * @param title title of the map
 * @param portrait image shown with it; empty for none
 * @param startGroup group shown first; empty for none
 * @param branches the branches, unmodifiable
 */
public record VnTopicMap(String title, String portrait, String startGroup, List<Branch> branches) {
  /** Story variable with the path of the map to show instead of the choice menus. */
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
    /** Returns whether the player has finished this lesson in the running story. */
    boolean completed(VnScene scene) {
      return Boolean.TRUE.equals(scene.getState().getVariable(completedFlag));
    }
  }

  /**
   * Loads a map. An entry without a title gets its label as title.
   *
   * @param root project folder, or {@code null} for the game's assets
   * @param path path within the config assets
   * @return the map with all its levels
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

  /**
   * Reads the lessons directly below an entry.
   *
   * @param route label of the entry
   */
  private static List<Lesson> lessons(Properties data, String route) {
    return keys(data, route + ".lessons").stream().map(target ->
        new Lesson(target, title(data, target), data.getProperty(target + ".icon", ""),
            data.getProperty(target + ".completed", ""))).toList();
  }

  /** Returns the assets of a project folder, or those of the running game for {@code null}. */
  static AssetCatalog assets(File root) {
    return root == null ? new AssetCatalog() : new AssetCatalog(new FilesystemAssetManager(root.toPath()));
  }

  /**
   * Finds the choice that leads to a label.
   *
   * @param node current node of the story; may be {@code null}
   * @param target label to look for
   * @return index of the first enabled choice that leads there, or -1 if there is none or the node isn't a
   *     choice
   */
  static int choiceIndex(VnNode node, String target) {
    if (node == null || node.getType() != VnNodeType.CHOICE) return -1;
    for (int i = 0; i < node.getChoices().size(); i++) {
      var choice = node.getChoices().get(i);
      if (choice.isEnabled() && target.equals(choice.getTargetLabel())) return i;
    }
    return -1;
  }

  /**
   * Goes to an entry of the map by selecting choices in the story.
   *
   * <p>It starts with the last of the targets that the current menu offers. If the menu offers none of them,
   * the choice {@code topics} is selected first, which leads back to the main menu, and then all targets in
   * order.
   *
   * @param scene running story
   * @param targets labels from the branch to the lesson; empty ones are skipped
   * @return {@code true} if all choices were found. Otherwise the story stays where the last one that was found
   *     has led.
   */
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

  /**
   * Selects the choice that leads to a label.
   *
   * @return whether the choice exists and the story has moved on
   */
  private static boolean select(VnScene scene, String target) {
    VnNode node = scene.getState().getCurrentNode();
    int index = choiceIndex(node, target);
    if (index < 0) return false;
    scene.selectChoice(index);
    return scene.getState().getCurrentNode() != node;
  }

  /** Returns the title of an entry, or its label if it has none. */
  private static String title(Properties data, String key) {
    return data.getProperty(key + ".title", key);
  }

  /** Reads a list separated by commas. Empty and repeated entries are left out. */
  private static List<String> keys(Properties data, String key) {
    return java.util.Arrays.stream(data.getProperty(key, "").split(","))
        .map(String::strip).filter(value -> !value.isEmpty()).distinct().toList();
  }
}
