package com.jvn.core.vn;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A character declared in a script, with its names, pictures and layers.
 *
 * <p>Each expression, such as {@code happy}, is a picture. It can also be put together from layers, which are
 * declared once and used by several expressions. {@code neutral} is the expression that is shown when another
 * one is missing. Layers can belong to groups, and groups to other groups, so that a timeline can move an arm
 * with everything that belongs to it.
 *
 * <p>A finished character doesn't change. The {@link Builder} can be asked for what was declared so far,
 * because the parser needs that for later declarations. Where the character stands and how it looks at the
 * moment is kept in {@link VnState}.
 */
public class VnCharacter {
  private final String id;
  private final String displayName;
  private final String nameColor;
  private final double scale;
  private final Map<String, String> expressions; // expression name -> image path
  private final Map<String, String> layerPaths; // @charlayer id -> image path
  private final Map<String, List<String>> expressionLayerIds; // expression name -> ordered @charlayer ids
  private final Map<String, LayerGroup> layerGroups; // @chargroup id -> layer group metadata

  private VnCharacter(Builder builder) {
    this.id = builder.id;
    this.displayName = builder.displayName;
    this.nameColor = builder.nameColor;
    this.scale = builder.scale;
    this.expressions = new HashMap<>(builder.expressions);
    this.layerPaths = new HashMap<>(builder.layerPaths);
    this.expressionLayerIds = new HashMap<>(builder.expressionLayerIds);
    this.layerGroups = new LinkedHashMap<>(builder.layerGroups);
  }

  public String getId() { return id; }
  /** Returns the name shown to the player. It is the id if none was declared. */
  public String getDisplayName() { return displayName; }
  /**
   * Returns the color of the name above the dialogue as {@code #RRGGBB} or {@code #RRGGBBAA}, or {@code null}
   * for the default.
   */
  public String getNameColor() { return nameColor; }
  /**
   * Returns the size of the pictures relative to the usual height of characters, 0.1 through 3. It applies
   * wherever the character is shown.
   */
  public double getScale() { return scale; }
  /**
   * Returns the picture of an expression.
   *
   * @param expression name of the expression
   * @return its picture. If it isn't declared, that of {@code neutral}, and {@code null} if there is neither.
   */
  public String getExpressionPath(String expression) {
    return expressions.getOrDefault(expression, expressions.get("neutral"));
  }
  /** Returns whether an expression is declared, without using {@code neutral} as a fallback. */
  public boolean hasExpression(String expression) {
    return expressions.containsKey(expression);
  }
  /**
   * Returns the picture of a layer that was declared on its own, or {@code null} if there is no such layer. The
   * id must be spelled as declared.
   */
  public String getLayerPath(String layerId) {
    return layerPaths.get(layerId);
  }
  /**
   * Returns the picture of each layer that was declared on its own, by layer id. The map is an unmodifiable
   * copy.
   */
  public Map<String, String> getLayerPaths() {
    return Map.copyOf(layerPaths);
  }
  /**
   * Returns the ids of all layers, whether declared on their own or only named by an expression. The set is an
   * unmodifiable copy in no particular order.
   */
  public Set<String> getLayerIds() {
    LinkedHashSet<String> ids = new LinkedHashSet<>();
    for (List<String> expressionIds : expressionLayerIds.values()) {
      ids.addAll(expressionIds);
    }
    ids.addAll(layerPaths.keySet());
    return Set.copyOf(ids);
  }
  /**
   * Returns the layers of an expression.
   *
   * @param expression name of the expression
   * @return its layers, the lowest one first. If it is unknown or has none, those of {@code neutral}; empty if
   *     that has none either.
   */
  public List<String> getExpressionLayerIds(String expression) {
    List<String> ids = expressionLayerIds.get(expression);
    if ((ids == null || ids.isEmpty()) && !"neutral".equals(expression)) {
      ids = expressionLayerIds.get("neutral");
    }
    return ids == null ? List.of() : ids;
  }
  /**
   * Returns the layers of all expressions that have some, by expression. Expressions that are a single picture
   * are missing. The map is an unmodifiable copy.
   */
  public Map<String, List<String>> getExpressionLayerIdsByName() {
    return Map.copyOf(expressionLayerIds);
  }
  /**
   * Finds a layer group by its id. Surrounding spaces are ignored.
   *
   * @return the group, or {@code null} if there is none or the id is blank
   */
  public LayerGroup getLayerGroup(String groupId) {
    if (groupId == null || groupId.isBlank()) return null;
    return layerGroups.get(groupId.trim());
  }
  /** Returns the layer groups by id as an unmodifiable copy. */
  public Map<String, LayerGroup> getLayerGroups() {
    return Map.copyOf(layerGroups);
  }
  /**
   * Returns the groups that move a layer, from the outermost to the innermost. If several groups contain the
   * layer itself, the one that is nested deepest counts, with the groups around it. Groups that contain one
   * another in a circle are listed once.
   *
   * @param layerId id of the layer, in any spelling
   * @return the groups, unmodifiable; empty if the layer is in none
   */
  public List<LayerGroup> getLayerGroupChainForLayer(String layerId) {
    if (layerGroups.isEmpty() || layerId == null || layerId.isBlank()) return List.of();
    LayerGroup deepest = null;
    int deepestDepth = -1;
    for (LayerGroup group : layerGroups.values()) {
      if (group == null || !group.containsLayerId(layerId)) continue;
      int depth = layerGroupDepth(group.id(), new LinkedHashSet<>());
      if (depth > deepestDepth) {
        deepest = group;
        deepestDepth = depth;
      }
    }
    if (deepest == null) return List.of();

    LinkedHashSet<String> seen = new LinkedHashSet<>();
    List<LayerGroup> chain = new java.util.ArrayList<>();
    LayerGroup current = deepest;
    while (current != null && seen.add(current.id())) {
      chain.add(0, current);
      String parent = current.parentId();
      current = parent == null || parent.isBlank() ? null : layerGroups.get(parent);
    }
    return List.copyOf(chain);
  }

  /**
   * Returns in how many other groups a group is nested.
   *
   * @param groupId id of the group
   * @param seen groups visited so far, so that a circle ends the search
   */
  private int layerGroupDepth(String groupId, Set<String> seen) {
    if (groupId == null || groupId.isBlank() || !seen.add(groupId)) return 0;
    LayerGroup group = layerGroups.get(groupId);
    if (group == null || group.parentId().isBlank()) return 0;
    return 1 + layerGroupDepth(group.parentId(), seen);
  }

  /**
   * Returns whether two layer ids mean the same layer in different spellings, such as {@code eyes_happy} and
   * {@code eyes=happy}.
   */
  private static boolean equivalentLayerId(String left, String right) {
    if (left == null || right == null) return false;
    String a = left.trim();
    String b = right.trim();
    if (a.equals(b)) return true;
    return LayeredCharacterResolver.candidateLayerIds(a).contains(b)
        || LayeredCharacterResolver.candidateLayerIds(b).contains(a);
  }

  /**
   * Layers that move together. Groups can contain others.
   *
   * @param id identifier of the group
   * @param parentId group that contains it; empty for none
   * @param layerIds layers in it, unmodifiable
   * @param pivotX horizontal center of rotation as a fraction of the sprite's width
   * @param pivotY vertical center of rotation as a fraction of the sprite's height
   * @param hasPivot whether the author set the center of rotation
   */
  public record LayerGroup(
      String id,
      String parentId,
      List<String> layerIds,
      double pivotX,
      double pivotY,
      boolean hasPivot
  ) {
    /**
     * Trims the ids, turns {@code null} into empty values, and replaces a center of rotation that isn't finite
     * by the middle of the lower edge.
     */
    public LayerGroup {
      id = id == null ? "" : id.trim();
      parentId = parentId == null ? "" : parentId.trim();
      layerIds = layerIds == null ? List.of() : List.copyOf(layerIds);
      if (!Double.isFinite(pivotX)) pivotX = 0.5;
      if (!Double.isFinite(pivotY)) pivotY = 1.0;
    }

    /**
     * Returns whether a layer belongs to this group itself. Different spellings of its name count as the same
     * layer. Layers of groups inside this one aren't considered.
     */
    public boolean containsLayerId(String layerId) {
      if (layerId == null || layerId.isBlank() || layerIds.isEmpty()) return false;
      for (String member : layerIds) {
        if (equivalentLayerId(layerId, member)) return true;
      }
      return false;
    }
  }

  /** Starts a character that has its id as name, the usual size and no pictures. */
  public static Builder builder(String id) { return new Builder(id); }

  /** Collects the declarations of a character. Its getters return what was declared so far. */
  public static class Builder {
    private final String id;
    private String displayName;
    private String nameColor;
    private double scale;
    private final Map<String, String> expressions = new HashMap<>();
    private final Map<String, String> layerPaths = new HashMap<>();
    private final Map<String, List<String>> expressionLayerIds = new HashMap<>();
    private final Map<String, LayerGroup> layerGroups = new LinkedHashMap<>();

    private Builder(String id) {
      this.id = id;
      this.displayName = id;
      this.nameColor = null;
      this.scale = 1.0;
    }

    /** Sets the name shown to the player. */
    public Builder displayName(String name) { this.displayName = name; return this; }
    /** Sets the color of the name above the dialogue. Blank means the default. The color isn't checked here. */
    public Builder nameColor(String color) {
      this.nameColor = color == null || color.isBlank() ? null : color.trim();
      return this;
    }
    /**
     * Sets the size relative to the default.
     *
     * @param scale 0.1 through 3
     * @throws IllegalArgumentException if it is out of range
     */
    public Builder scale(double scale) {
      if (!Double.isFinite(scale) || scale < 0.1 || scale > 3.0) {
        throw new IllegalArgumentException("Character scale must be between 0.1 and 3.0");
      }
      this.scale = scale;
      return this;
    }
    public String getDisplayName() { return displayName; }
    public String getNameColor() { return nameColor; }
    public double getScale() { return scale; }
    public boolean hasExpression(String name) { return expressions.containsKey(name); }
    /**
     * Returns the picture of an expression, or {@code null} if it isn't declared. Unlike in the finished
     * character, {@code neutral} isn't used as a fallback.
     */
    public String getExpressionPath(String name) { return expressions.get(name); }
    /** Returns the picture of a layer, or {@code null} if it isn't declared. */
    public String getLayerPath(String layerId) { return layerPaths.get(layerId); }
    /**
     * Returns the ids of the layers declared on their own. Unlike in the finished character, layers that only
     * an expression names are left out.
     */
    public Set<String> getLayerIds() { return Set.copyOf(layerPaths.keySet()); }
    /**
     * Returns the layers of an expression. Unlike in the finished character, {@code neutral} isn't used as a
     * fallback.
     */
    public List<String> getExpressionLayerIds(String name) {
      List<String> ids = expressionLayerIds.get(name);
      return ids == null ? List.of() : ids;
    }
    /** Returns the group with this id, or {@code null} if there is none. */
    public LayerGroup getLayerGroup(String groupId) {
      if (groupId == null || groupId.isBlank()) return null;
      return layerGroups.get(groupId.trim());
    }
    /** Returns the layer groups declared so far as an unmodifiable copy. */
    public Map<String, LayerGroup> getLayerGroups() {
      return Map.copyOf(layerGroups);
    }
    /** Adds an expression that consists of one image, replacing one with the same name. */
    public Builder addExpression(String name, String imagePath) {
      expressions.put(name, imagePath);
      expressionLayerIds.remove(name);
      return this;
    }
    /**
     * Adds an expression, replacing one with the same name.
     *
     * @param name name of the expression
     * @param imagePath path of its picture, or the pictures of all its layers as one text
     * @param layerIds its layers, the lowest one first; {@code null} or empty if it is a single picture
     */
    public Builder addExpression(String name, String imagePath, List<String> layerIds) {
      expressions.put(name, imagePath);
      if (layerIds == null || layerIds.isEmpty()) {
        expressionLayerIds.remove(name);
      } else {
        expressionLayerIds.put(name, List.copyOf(layerIds));
      }
      return this;
    }
    /**
     * Adds a layer group without a center of rotation of its own. See
     * {@link #addLayerGroup(String, String, List, double, double, boolean)}.
     */
    public Builder addLayerGroup(String groupId, String parentId, List<String> layerIds) {
      return addLayerGroup(groupId, parentId, layerIds, 0.5, 1.0, false);
    }
    /**
     * Adds a layer group, replacing one with the same id. Ignored if the id is blank or there are no layers.
     *
     * @param parentId group that contains it, or {@code null}
     * @param pivotX horizontal center of rotation as a fraction of the sprite's width
     * @param pivotY vertical center of rotation as a fraction of the sprite's height
     * @param hasPivot whether the center of rotation was set by the author
     */
    public Builder addLayerGroup(String groupId,
                                 String parentId,
                                 List<String> layerIds,
                                 double pivotX,
                                 double pivotY,
                                 boolean hasPivot) {
      if (groupId != null && !groupId.isBlank() && layerIds != null && !layerIds.isEmpty()) {
        layerGroups.put(groupId.trim(), new LayerGroup(groupId, parentId, layerIds, pivotX, pivotY, hasPivot));
      }
      return this;
    }
    /**
     * Adds a layer picture that expressions can use, replacing one with the same id. Ignored if the id or path
     * is blank.
     */
    public Builder addLayer(String layerId, String path) {
      if (layerId != null && !layerId.isBlank() && path != null && !path.isBlank()) {
        layerPaths.put(layerId, path);
      }
      return this;
    }
    public VnCharacter build() { return new VnCharacter(this); }
  }
}
