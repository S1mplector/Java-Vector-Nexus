package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;

/**
 * Finding and changing the image chosen in each layer group, as Image Attributes and the Layered Image
 * Visualizer do it. The class keeps nothing; selecting an image fires the action of its box like a choice of
 * the user.
 *
 * <p>The groups are given as a map from group name to the box that chooses its image. The first item of each
 * box is {@link LayerOption#none()}. Names are compared as cleaned up by {@link LayeredAssetNames#sanitizeId},
 * so case and separators don't matter.
 */
final class LayerChoices {
  private LayerChoices() {}

  /**
   * Selects the next image of a group and starts over after the last one. The empty option is skipped, so the
   * layer never disappears. Nothing happens for {@code null} or a box without images.
   *
   * @param direction negative for the previous image, otherwise the next one
   */
  static void cycle(ComboBox<LayerOption> box, int direction) {
    if (box == null || box.getItems().size() <= 1) return;
    int current = Math.max(0, box.getSelectionModel().getSelectedIndex());
    int next = current + (direction < 0 ? -1 : 1);
    if (next < 1) next = box.getItems().size() - 1;
    if (next >= box.getItems().size()) next = 1;
    box.getSelectionModel().select(next);
  }

  /**
   * Selects an image for each group, and skips groups and images that aren't found.
   *
   * @param assignments group names and image labels as the user typed them
   * @param groupAliases other names for groups, such as {@code lips} for {@code mouth}
   * @return the number of groups that were found and set
   */
  static int select(
      Map<String, ComboBox<LayerOption>> boxes, Map<String, String> assignments, Map<String, String> groupAliases) {
    int selected = 0;
    for (Map.Entry<String, String> entry : assignments.entrySet()) {
      ComboBox<LayerOption> box = boxes.get(findGroup(boxes, entry.getKey(), groupAliases));
      LayerOption option = findOption(box, entry.getValue());
      if (option == null) continue;
      box.getSelectionModel().select(option);
      selected++;
    }
    return selected;
  }

  /**
   * Finds a group by the name that the user typed. An exact match wins; otherwise it is the first group whose
   * name contains the typed one or is contained in it.
   *
   * @param name typed name or alias
   * @param groupAliases other names for groups, by alias
   * @return name of the group as in {@code boxes}, or {@code null}
   */
  private static String findGroup(
      Map<String, ComboBox<LayerOption>> boxes, String name, Map<String, String> groupAliases) {
    String key = sanitizeId(name);
    if (key.isBlank()) return null;
    String wanted = groupAliases.getOrDefault(key, key);
    for (String group : boxes.keySet()) {
      if (sanitizeId(group).equals(wanted)) return group;
    }
    for (String group : boxes.keySet()) {
      String id = sanitizeId(group);
      if (id.contains(wanted) || wanted.contains(id)) return group;
    }
    return null;
  }

  /**
   * Returns the option with this label, otherwise the first whose label partly matches. The words {@code none},
   * {@code off} and {@code clear} return the empty option. Returns null if nothing matches or {@code box} is null.
   */
  static LayerOption findOption(ComboBox<LayerOption> box, String label) {
    if (box == null) return null;
    String wanted = sanitizeId(label);
    if (wanted.isBlank()) return null;
    if ("none".equals(wanted) || "off".equals(wanted) || "clear".equals(wanted)) {
      return box.getItems().isEmpty() ? null : box.getItems().get(0);
    }
    for (LayerOption option : box.getItems()) {
      if (option == null || option.isNone()) continue;
      if (sanitizeId(option.label).equals(wanted)) return option;
    }
    for (LayerOption option : box.getItems()) {
      if (option == null || option.isNone()) continue;
      String id = sanitizeId(option.label);
      if (id.contains(wanted) || wanted.contains(id)) return option;
    }
    return null;
  }

  /**
   * Returns true if the group's name or one of its images contains the filter.
   *
   * @param filter the search text after {@link LayeredAssetNames#sanitizeId}; blank matches every group
   */
  static boolean matchesFilter(Map<String, ComboBox<LayerOption>> boxes, String group, String filter) {
    if (filter == null || filter.isBlank()) return true;
    if (sanitizeId(group).contains(filter)) return true;
    ComboBox<LayerOption> box = boxes.get(group);
    if (box == null) return false;
    for (LayerOption option : box.getItems()) {
      if (option == null || option.isNone()) continue;
      if (sanitizeId(option.label).contains(filter)) return true;
    }
    return false;
  }

  /**
   * Shows the rows of the groups that match a search text, in the given order, or a message if none does.
   *
   * @param filter the search text as the user typed it
   */
  static void showMatchingRows(Pane target, List<String> groups, Map<String, ComboBox<LayerOption>> boxes,
      Map<String, ? extends Node> rows, String filter) {
    String wanted = sanitizeId(filter);
    List<Node> shown = new ArrayList<>();
    for (String group : groups) {
      Node row = rows.get(group);
      if (row != null && matchesFilter(boxes, group, wanted)) shown.add(row);
    }
    if (shown.isEmpty()) {
      Label empty = new Label("No attributes match the current filter.");
      empty.getStyleClass().add("sidebar-tool-summary");
      shown.add(empty);
    }
    target.getChildren().setAll(shown);
  }

  /**
   * Returns the chosen images as attributes, such as {@code eyes_open}. Groups without an image are left out.
   * The result can be read back with {@link LayeredAssetNames#parseAttributeAssignments}, except for groups
   * with an underscore in their name.
   *
   * @param groups the groups in the order of the result
   */
  static List<String> attributes(Map<String, ComboBox<LayerOption>> boxes, List<String> groups) {
    List<String> attributes = new ArrayList<>();
    for (String group : groups) {
      ComboBox<LayerOption> box = boxes.get(group);
      LayerOption option = box == null ? null : box.getValue();
      if (option == null || option.isNone()) continue;
      String groupId = sanitizeId(group);
      String optionId = sanitizeId(option.label);
      if (groupId.isBlank() || optionId.isBlank()) continue;
      attributes.add(groupId + "_" + optionId);
    }
    return attributes;
  }
}
