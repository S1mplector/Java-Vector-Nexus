package com.jvn.core.vn;

import com.jvn.core.scene2d.Entity2D;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * Blur, brightness, color matrix, transform matrix and depth that timelines gave a whole character. Only values that
 * differ from the usual ones are kept. Instances don't change.
 */
public final class VnTimelineEffects {
  /** No effects. */
  public static final VnTimelineEffects NONE = new VnTimelineEffects(new TreeMap<>());
  /** Key of the depth, which is the distance to the character's layer order. */
  static final String DEPTH = "depth";
  private static final String BRIGHTNESS = "effect.brightness";
  /** Another name that timelines may use for the brightness. */
  private static final String EXPOSURE = "effect.exposure";

  private final TreeMap<String, Double> values;
  private final Entity2D entity = new Entity2D();

  private VnTimelineEffects(TreeMap<String, Double> values) {
    this.values = values;
    values.forEach((key, value) -> {
      if (!key.equals(DEPTH)) entity.applyCustomProperty(key, value);
    });
  }

  /** Returns whether a timeline property is one of these effects. The depth isn't such a property. */
  static boolean isEffect(String key) {
    return (key.startsWith("effect.") || key.startsWith("matrix.") || key.startsWith("color."))
        && Entity2D.getAnimatableProperty(key) != null;
  }

  /** Returns these effects with some of them changed. Unknown keys and values that aren't finite are ignored. */
  VnTimelineEffects with(Map<String, Double> changes) {
    TreeMap<String, Double> changed = new TreeMap<>(values);
    changes.forEach((name, value) -> {
      String key = name.equals(EXPOSURE) ? BRIGHTNESS : name;
      boolean depth = key.equals(DEPTH);
      if (!Double.isFinite(value) || (!depth && !isEffect(key))) return;
      double usual = depth ? 0.0 : Entity2D.getAnimatableProperty(key).getDefaultValue();
      if (value == usual) {
        changed.remove(key);
      } else {
        changed.put(key, value);
      }
    });
    if (changed.equals(values)) return this;
    return changed.isEmpty() ? NONE : new VnTimelineEffects(changed);
  }

  /** Returns whether the character looks as it does without timelines. */
  public boolean isEmpty() {
    return values.isEmpty();
  }

  /** Returns an entity with the blur, brightness and matrices, for reading only. */
  public Entity2D entity() {
    return entity;
  }

  /** Returns how far in front of its layer order the character is drawn. Negative values are behind it. */
  public double depthOffset() {
    return values.getOrDefault(DEPTH, 0.0);
  }

  /** The effects as text such as {@code depth=5.0;effect.blur=3.0}, for saves. */
  String toText() {
    StringBuilder text = new StringBuilder();
    values.forEach((key, value) -> text.append(text.isEmpty() ? "" : ";").append(key).append('=').append(value));
    return text.toString();
  }

  /** Reads {@link #toText()}. Damaged effects are left out. */
  static VnTimelineEffects fromText(@Nullable String text) {
    if (text == null || text.isBlank()) return NONE;
    Map<String, Double> read = new TreeMap<>();
    for (String effect : text.split(";")) {
      int equals = effect.indexOf('=');
      if (equals < 0) continue;
      try {
        read.put(effect.substring(0, equals).trim(), Double.parseDouble(effect.substring(equals + 1)));
      } catch (NumberFormatException damaged) {
        // reason: one damaged effect must not stop the rest of the save from loading
        continue;
      }
    }
    return NONE.with(read);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof VnTimelineEffects effects && values.equals(effects.values);
  }

  @Override
  public int hashCode() {
    return values.hashCode();
  }

  @Override
  public String toString() {
    return "VnTimelineEffects[" + toText() + "]";
  }
}
