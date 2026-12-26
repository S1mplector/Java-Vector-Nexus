package com.jvn.scripting.jes.runtime;

import java.util.HashMap;
import java.util.Map;

/**
 * An item definition from a script. Its properties, such as {@code maxStack}, are kept as written and
 * interpreted by {@link JesScene2D}.
 */
public class Item {
  private String id;
  private final Map<String,Object> props = new HashMap<>();

  public String getId() { return id; }

  public void setId(String id) { this.id = id; }

  /** Returns the live, mutable map of properties. */
  public Map<String,Object> getProps() { return props; }

  /** Returns a property's value, or {@code null} if the item doesn't have it. */
  public Object getProp(String key) { return props.get(key); }
}
