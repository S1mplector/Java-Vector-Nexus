package com.jvn.core.vn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jvn.core.vn.stage.VnStagePreset;

/**
 * A story ready to be played: its steps, the labels between them, and the characters, backgrounds, stage
 * lightings and groups that the script declares. Parsers and {@link VnScenarioBuilder} make it, and
 * {@link VnScene} plays it.
 *
 * <p>A step is identified by its index in the list of steps, which changes when the script is edited. Saves store
 * indexes together with an outline of the script, by which {@code VnSaveManager} finds the same steps again.
 *
 * <p>The scenario itself holds nothing about the running story; that is kept in {@link VnState}. Treat it as
 * unmodifiable: some of its getters return the internal collections, as noted there.
 */
public class VnScenario {
  /** The ID of every script that has no {@code @scenario} line. */
  public static final String UNTITLED_ID = "untitled";

  private final String id;
  private final List<VnNode> nodes;
  private final Map<String, Integer> labels; // label -> node index
  private final Map<String, VnCharacter> characters;
  private final Map<String, VnBackground> backgrounds;
  private final Map<String, VnStagePreset> stagePresets;
  private final Map<String, VnGroup> groups;

  private VnScenario(Builder builder) {
    this.id = builder.id;
    this.nodes = new ArrayList<>(builder.nodes);
    this.labels = new HashMap<>(builder.labels);
    this.characters = new HashMap<>(builder.characters);
    this.backgrounds = new HashMap<>(builder.backgrounds);
    this.stagePresets = new HashMap<>(builder.stagePresets);
    this.groups = new HashMap<>(builder.groups);
  }

  /**
   * Returns the id from the script's {@code @scenario} line, or {@link #UNTITLED_ID}. Saves use it to recognize
   * the story.
   */
  public String getId() { return id; }
  /** Returns the steps in the order of the script. This is the internal list, not a copy. */
  public List<VnNode> getNodes() { return nodes; }
  /** Returns the node at an index, or {@code null} if it is out of range. */
  public VnNode getNode(int index) {
    return index >= 0 && index < nodes.size() ? nodes.get(index) : null;
  }
  /**
   * Returns where a label is.
   *
   * @param label name of the label
   * @return index of the step after the label, which can be one more than the last step, or {@code null} if
   *     there is no such label
   */
  public Integer getLabelIndex(String label) { return labels.get(label); }
  /** A snapshot of entry points for debuggers and route analysis. */
  public Map<String, Integer> getLabels() { return Map.copyOf(labels); }
  /**
   * Returns the label under which a step is, that is, the nearest one above it. If several labels are at the
   * same place, one of them is returned.
   *
   * @param nodeIndex index of the step
   * @return the label, or {@code null} if the step comes before all labels
   */
  public String findLabelAtOrBefore(int nodeIndex) {
    String best = null;
    int bestIndex = Integer.MIN_VALUE;
    for (Map.Entry<String, Integer> entry : labels.entrySet()) {
      Integer index = entry.getValue();
      if (index == null || index > nodeIndex || index < bestIndex) continue;
      bestIndex = index;
      best = entry.getKey();
    }
    return best;
  }
  /** Returns the character with this id, or {@code null} if there is none. */
  public VnCharacter getCharacter(String id) { return characters.get(id); }
  /** Returns the characters by id as an unmodifiable copy. */
  public Map<String, VnCharacter> getCharacters() { return Map.copyOf(characters); }
  /** Returns the background with this id, or {@code null} if there is none. */
  public VnBackground getBackground(String id) { return backgrounds.get(id); }
  /** Returns the backgrounds by id as an unmodifiable copy. */
  public Map<String, VnBackground> getBackgrounds() { return Map.copyOf(backgrounds); }
  /** Returns the stage lighting with this id, or {@code null} if there is none. */
  public VnStagePreset getStagePreset(String id) { return stagePresets.get(id); }
  /** Returns the stage lightings by id. This is the internal map, not a copy. */
  public Map<String, VnStagePreset> getStagePresets() { return stagePresets; }
  /** Returns the group with this id, or {@code null} if there is none. */
  public VnGroup getGroup(String id) { return groups.get(id); }
  /** Returns the groups by id. This is the internal map, not a copy. */
  public Map<String, VnGroup> getGroups() { return groups; }

  /**
   * Starts an empty scenario.
   *
   * @param id id by which saves recognize the story
   */
  public static Builder builder(String id) { return new Builder(id); }

  /** Collects the parts of a scenario. A declaration with the id of an earlier one replaces it. */
  public static class Builder {
    private final String id;
    private final List<VnNode> nodes = new ArrayList<>();
    private final Map<String, Integer> labels = new HashMap<>();
    private final Map<String, VnCharacter> characters = new HashMap<>();
    private final Map<String, VnBackground> backgrounds = new HashMap<>();
    private final Map<String, VnStagePreset> stagePresets = new HashMap<>();
    private final Map<String, VnGroup> groups = new HashMap<>();
    private String sourceName;
    private int sourceLine;

    private Builder(String id) { this.id = id; }

    /**
     * Adds a step at the end. If it has no source line, it is replaced by a copy with the line set with
     * {@link #sourceLine}.
     */
    public Builder addNode(VnNode node) {
      if (node != null && node.getSourceLine() <= 0 && sourceLine > 0) {
        node = node.withSourceLine(sourceName, sourceLine);
      }
      nodes.add(node);
      return this;
    }

    /**
     * Sets the script line for the steps that follow and don't have one, so that errors can name it. 0 or less
     * means it is unknown.
     */
    public Builder sourceLine(int line) {
      return sourceLocation(null, line);
    }

    Builder sourceLocation(String source, int line) {
      sourceName = source;
      sourceLine = Math.max(0, line);
      return this;
    }

    /**
     * Sets a label at the next step that is added. If there already is one with this name, it moves here; the
     * parser is responsible for reporting duplicates.
     */
    public Builder addLabel(String label) {
      labels.put(label, nodes.size());
      return this;
    }

    /** Declares a character. */
    public Builder addCharacter(VnCharacter character) {
      characters.put(character.getId(), character);
      return this;
    }

    /** Declares a background. */
    public Builder addBackground(VnBackground background) {
      backgrounds.put(background.getId(), background);
      return this;
    }

    /** Declares a stage lighting. Ignored if it is {@code null} or has no id. */
    public Builder addStagePreset(VnStagePreset stagePreset) {
      if (stagePreset != null && !stagePreset.getId().isBlank()) {
        stagePresets.put(stagePreset.getId(), stagePreset);
      }
      return this;
    }

    /** Declares a group. Ignored if it is {@code null} or has a blank id. */
    public Builder addGroup(VnGroup group) {
      if (group != null && !group.id().isBlank()) {
        groups.put(group.id(), group);
      }
      return this;
    }

    /** Returns the scenario with copies of everything added so far. */
    public VnScenario build() { return new VnScenario(this); }
  }
}
