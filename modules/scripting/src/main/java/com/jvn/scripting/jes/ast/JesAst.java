package com.jvn.scripting.jes.ast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The syntax tree that {@link com.jvn.scripting.jes.JesParser} makes from a JES script. The nodes are plain
 * mutable holders. A {@code props} map holds the values written in the script as {@link Double}, {@link
 * Boolean}, {@link String} or, for colors, {@code double[]}; it has no defaults for missing properties.
 */
public class JesAst {
  /** A whole script: its scenes in source order. */
  public static class Program {
    public final List<SceneDecl> scenes = new ArrayList<>();
  }
  /** One {@code scene} block. {@code props} holds only the properties written directly in the scene. */
  public static class SceneDecl {
    public String name;
    public final Map<String,Object> props = new HashMap<>();
    public final List<EntityDecl> entities = new ArrayList<>();
    public final List<InputBinding> bindings = new ArrayList<>();
    public final List<TimelineAction> timeline = new ArrayList<>();
    public final List<TilesetDecl> tilesets = new ArrayList<>();
    public final List<MapDecl> maps = new ArrayList<>();
    public final List<ItemDecl> items = new ArrayList<>();
  }
  /** One {@code entity} block with its components in source order. */
  public static class EntityDecl {
    public String name;
    public final List<ComponentDecl> components = new ArrayList<>();
  }
  /** One {@code component} block. {@code type} is the name as written, which may be unknown to the engine. */
  public static class ComponentDecl {
    public String type;
    public final Map<String,Object> props = new HashMap<>();
  }
  /** An {@code on key "..." do ...} binding of a key name to an action with optional properties. */
  public static class InputBinding {
    public String key;
    public String action;
    public final Map<String,Object> props = new HashMap<>();
  }
  /**
   * One timeline step. Property names are canonical, so a script's {@code duration} appears as {@code dur}.
   *
   * <p>{@code target} is the entity for most actions, the function name for {@code call} and the event type
   * for {@code event}. The shorthands {@code expression}, {@code show}, {@code hide}, {@code replace} and
   * {@code scene} are stored as type {@code event}. {@code children} is used by {@code parallel} and {@code
   * loop}.
   */
  public static class TimelineAction {
    public String type; // wait, move, rotate, scale, call
    public String target; // optional entity name
    public final Map<String,Object> props = new HashMap<>();
    public final List<TimelineAction> children = new ArrayList<>();
  }
  /** One {@code tileset} block. */
  public static class TilesetDecl {
    public String name;
    public final Map<String,Object> props = new HashMap<>();
  }
  /** One {@code map} block with its layers in drawing order. */
  public static class MapDecl {
    public String name;
    public final Map<String,Object> props = new HashMap<>();
    public final List<MapLayerDecl> layers = new ArrayList<>();
  }
  /** One {@code layer} block of a map. */
  public static class MapLayerDecl {
    public String name;
    public final Map<String,Object> props = new HashMap<>();
  }
  /** One {@code item} block, which defines an item that inventories can refer to by id. */
  public static class ItemDecl {
    public String id;
    public final Map<String,Object> props = new HashMap<>();
  }
}
