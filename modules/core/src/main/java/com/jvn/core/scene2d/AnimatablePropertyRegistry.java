package com.jvn.core.scene2d;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ToDoubleFunction;

/**
 * Registry of named numeric properties that can be animated against a target type.
 *
 * <p>This is used by Puppeteer timelines to route arbitrary custom channels
 * onto engine objects without hardcoding every property into the timeline model.</p>
 */
public final class AnimatablePropertyRegistry<T> {
  /**
   * A property that can be animated.
   *
   * @param <T> type of the objects that have it
   */
  public static final class Definition<T> {
    private final String key;
    private final double defaultValue;
    private final ToDoubleFunction<T> getter;
    private final ObjDoubleConsumer<T> setter;

    /** Creates a property. The registry has already checked the key. */
    private Definition(
        String key,
        double defaultValue,
        ToDoubleFunction<T> getter,
        ObjDoubleConsumer<T> setter
    ) {
      this.key = key;
      this.defaultValue = defaultValue;
      this.getter = getter;
      this.setter = setter;
    }

    /** Returns the name used in timelines. */
    public String getKey() { return key; }
    /** Returns the value that the property has without an animation. */
    public double getDefaultValue() { return defaultValue; }
    /** Returns whether the property can be read. */
    public boolean hasGetter() { return getter != null; }
    /** Returns whether the property can be changed. */
    public boolean hasSetter() { return setter != null; }

    /** Returns the property's value, or its default if it has no getter or the target is {@code null}. */
    public double getValue(T target) {
      return getter != null && target != null ? getter.applyAsDouble(target) : defaultValue;
    }

    /** Changes the property. Does nothing if it has no setter or the target is {@code null}. */
    public void setValue(T target, double value) {
      if (setter != null && target != null) setter.accept(target, value);
    }
  }

  private final Map<String, Definition<T>> definitions = new LinkedHashMap<>();

  /**
   * Adds a property, replacing one with the same key.
   *
   * @param key name used in timelines; surrounding spaces are removed
   * @param defaultValue value to report without a getter
   * @param getter reads the property; may be {@code null}
   * @param setter changes the property; may be {@code null}
   * @throws IllegalArgumentException if the key is blank
   */
  public synchronized Definition<T> register(
      String key,
      double defaultValue,
      ToDoubleFunction<T> getter,
      ObjDoubleConsumer<T> setter
  ) {
    if (key == null || key.isBlank()) {
      throw new IllegalArgumentException("Property key must not be blank");
    }
    Definition<T> definition = new Definition<>(key.trim(), defaultValue, getter, setter);
    definitions.put(definition.getKey(), definition);
    return definition;
  }

  /** Returns the property with this key, or {@code null} if there is none. */
  public synchronized Definition<T> get(String key) {
    if (key == null || key.isBlank()) return null;
    return definitions.get(key.trim());
  }

  /** Returns whether a property is registered under a name. */
  public synchronized boolean contains(String key) {
    if (key == null || key.isBlank()) return false;
    return definitions.containsKey(key.trim());
  }

  /** Returns an unmodifiable view that follows later registrations. */
  public synchronized Collection<Definition<T>> definitions() {
    return Collections.unmodifiableCollection(definitions.values());
  }
}
