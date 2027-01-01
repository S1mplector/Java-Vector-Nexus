package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * The keyframes of one entity, listed separately for each {@link PropertyType} and each custom property.
 * Keyframes of the same property that are within 0.001 ms of each other count as being at the same time.
 *
 * <p>The lists are kept in order of time. {@link Keyframe}s can be changed directly, for example while one is
 * dragged; call {@link #sortKeyframes} afterwards if a time has changed.
 *
 * <p>For smooth playback, {@link #getValueAt} remembers between which keyframes it found the last value and
 * starts there next time. A track must therefore only be used from one thread, even for reading.
 */
public class EntityTrack {
    private static final double KEYFRAME_TIME_EPSILON_MS = 0.001;
    /** How many keyframes playback may skip forward before the position is searched for again. */
    private static final int MAX_CACHED_INDEX_ADVANCE = 8;
    /** Largest step in time for which the remembered position is used. Larger ones are jumps, not playback. */
    private static final double MAX_CACHED_TIME_ADVANCE_MS = 100.0;
    private static final PropertyType[] PROPERTY_TYPES = PropertyType.values();

    private final String entityName;
    private String parentGroupName;
    private final List<Keyframe>[] keyframes;
    /**
     * For each property, the index of the keyframe that followed the last requested time; -1 before the first
     * request.
     */
    private final int[] interpolationNextIndices;
    /** For each property, the last requested time; {@code NaN} before the first request. */
    private final double[] interpolationSampleTimes;
    private final EnumSet<PropertyType> animatedProperties;
    private final Map<String, List<Keyframe>> customKeyframes;
    private boolean expanded = true;
    private boolean visible = true;
    private boolean locked = false;
    private int layerOrder = 0;
    private int modCount = 0;

    /** Creates a track without keyframes. */
    public EntityTrack(String entityName) {
        this.entityName = entityName;
        this.keyframes = newKeyframeTable();
        this.interpolationNextIndices = new int[PROPERTY_TYPES.length];
        Arrays.fill(interpolationNextIndices, -1);
        this.interpolationSampleTimes = new double[PROPERTY_TYPES.length];
        Arrays.fill(interpolationSampleTimes, Double.NaN);
        this.animatedProperties = EnumSet.noneOf(PropertyType.class);
        this.customKeyframes = new java.util.LinkedHashMap<>();
    }

    /** Returns the name of the animated entity, or of the group for a group's track. */
    public String getEntityName() { return entityName; }

    /** Returns the name of the group that contains the entity, or {@code null}. */
    public String getParentGroupName() { return parentGroupName; }
    /** Sets the name of the containing group. This doesn't change the group's list of members. */
    public void setParentGroupName(String parentGroupName) { this.parentGroupName = parentGroupName; }
    /** Returns whether a group contains the entity. */
    public boolean hasParent() { return parentGroupName != null && !parentGroupName.isBlank(); }

    /** Returns whether the track is unfolded in the timeline, so that each property has its own row. */
    public boolean isExpanded() { return expanded; }
    /** Sets whether the track is unfolded in the timeline. */
    public void setExpanded(boolean expanded) { this.expanded = expanded; }

    /** Returns whether the preview shows the entity. */
    public boolean isVisible() { return visible; }
    /** Sets whether the preview shows the entity. This isn't the animated {@link PropertyType#VISIBILITY}. */
    public void setVisible(boolean visible) { this.visible = visible; }

    /** Returns whether the track is protected from editing. */
    public boolean isLocked() { return locked; }
    /** Sets whether the track is protected from editing. */
    public void setLocked(boolean locked) { this.locked = locked; }

    /** Returns the entity's place in the drawing order. */
    public int getLayerOrder() { return layerOrder; }
    /** Sets the entity's place in the drawing order. */
    public void setLayerOrder(int layerOrder) { this.layerOrder = layerOrder; }

    /**
     * Returns a number that grows when keyframes are added, replaced, sorted or removed through
     * this class. After editing a key directly, call {@link #sortKeyframes} to invalidate cached paths.
     */
    public int getModCount() { return modCount; }

    /**
     * Returns the keyframes of a property in order of time. The list isn't a copy, so change it only through
     * this class.
     */
    public List<Keyframe> getKeyframes(PropertyType property) {
        List<Keyframe> list = keyframesFor(property);
        return list != null ? list : Collections.emptyList();
    }

    /** Does the same as {@link #upsertKeyframe} without returning the keyframe. */
    public void addKeyframe(PropertyType property, Keyframe kf) {
        upsertKeyframe(property, kf);
    }

    /** Does the same as {@link #upsertCustomKeyframe} without returning the keyframe. */
    public void addCustomKeyframe(String propertyKey, Keyframe kf) {
        upsertCustomKeyframe(propertyKey, kf);
    }

    /**
     * Adds a keyframe or, if there is one at the same time, gives that one the new value. The existing keyframe
     * keeps its easing.
     *
     * @return the keyframe that is now in the track, or {@code null} if an argument is {@code null}
     */
    public Keyframe upsertKeyframe(PropertyType property, Keyframe kf) {
        if (property == null || kf == null) return null;
        int propertyIndex = property.ordinal();
        List<Keyframe> list = keyframes[propertyIndex];
        if (list == null) {
            list = new ArrayList<>();
            keyframes[propertyIndex] = list;
            animatedProperties.add(property);
        }
        int matchingIndex = lowerBound(list, kf.getTimeMs() - KEYFRAME_TIME_EPSILON_MS);
        if (matchingIndex < list.size()) {
            Keyframe existing = list.get(matchingIndex);
            if (Math.abs(existing.getTimeMs() - kf.getTimeMs()) <= KEYFRAME_TIME_EPSILON_MS) {
                // Keep easing shape on existing keyframe; only replace value/time.
                existing.setTimeMs(kf.getTimeMs());
                existing.setValue(kf.getValue());
                modCount++;
                return existing;
            }
        }
        list.add(lowerBound(list, kf.getTimeMs()), kf);
        modCount++;
        return kf;
    }

    /**
     * Adds or updates a keyframe of a custom property, as {@link #upsertKeyframe} does.
     *
     * @return the keyframe that is now in the track, or {@code null} if the key is blank or the keyframe is
     * {@code null}
     */
    public Keyframe upsertCustomKeyframe(String propertyKey, Keyframe kf) {
        if (propertyKey == null || propertyKey.isBlank() || kf == null) return null;
        String normalized = propertyKey.trim();
        List<Keyframe> list = customKeyframes.computeIfAbsent(normalized, k -> new ArrayList<>());
        int matchingIndex = lowerBound(list, kf.getTimeMs() - KEYFRAME_TIME_EPSILON_MS);
        if (matchingIndex < list.size()) {
            Keyframe existing = list.get(matchingIndex);
            if (Math.abs(existing.getTimeMs() - kf.getTimeMs()) <= KEYFRAME_TIME_EPSILON_MS) {
                existing.setTimeMs(kf.getTimeMs());
                existing.setValue(kf.getValue());
                modCount++;
                return existing;
            }
        }
        list.add(lowerBound(list, kf.getTimeMs()), kf);
        modCount++;
        return kf;
    }

    /** Removes a keyframe. Nothing happens if it isn't in the track. */
    public void removeKeyframe(PropertyType property, Keyframe kf) {
        List<Keyframe> list = keyframesFor(property);
        if (list != null) {
            if (list.remove(kf)) modCount++;
            if (list.isEmpty()) {
                keyframes[property.ordinal()] = null;
                animatedProperties.remove(property);
            }
        }
    }

    /** Removes a keyframe of a custom property. Nothing happens if it isn't in the track. */
    public void removeCustomKeyframe(String propertyKey, Keyframe kf) {
        if (propertyKey == null || propertyKey.isBlank()) return;
        List<Keyframe> list = customKeyframes.get(propertyKey.trim());
        if (list != null) {
            if (list.remove(kf)) modCount++;
            if (list.isEmpty()) customKeyframes.remove(propertyKey.trim());
        }
    }

    /**
     * Replaces all keyframes of a property. The list is copied and sorted; {@code null} or an empty list
     * removes the animation.
     */
    public void setKeyframes(PropertyType property, List<Keyframe> kfs) {
        if (property == null) return;
        modCount++;
        if (kfs == null || kfs.isEmpty()) {
            keyframes[property.ordinal()] = null;
            animatedProperties.remove(property);
        } else {
            List<Keyframe> copy = new ArrayList<>(kfs);
            Collections.sort(copy);
            keyframes[property.ordinal()] = copy;
            animatedProperties.add(property);
        }
    }

    /**
     * Returns the keyframes of a custom property in order of time. The list isn't a copy, so change it only
     * through this class.
     */
    public List<Keyframe> getCustomKeyframes(String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return Collections.emptyList();
        return customKeyframes.getOrDefault(propertyKey.trim(), Collections.emptyList());
    }

    /**
     * Replaces all keyframes of a custom property. The list is copied and sorted; {@code null} or an empty list
     * removes the animation.
     */
    public void setCustomKeyframes(String propertyKey, List<Keyframe> kfs) {
        if (propertyKey == null || propertyKey.isBlank()) return;
        String normalized = propertyKey.trim();
        modCount++;
        if (kfs == null || kfs.isEmpty()) {
            customKeyframes.remove(normalized);
        } else {
            customKeyframes.put(normalized, new ArrayList<>(kfs));
            sortCustomKeyframes(normalized);
        }
    }

    /** Restores the order of a property's keyframes after their times were changed directly. */
    public void sortKeyframes(PropertyType property) {
        List<Keyframe> list = keyframesFor(property);
        if (list != null) {
            Collections.sort(list);
            modCount++;
        }
    }

    /** Restores the order of a custom property's keyframes after their times were changed directly. */
    public void sortCustomKeyframes(String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return;
        List<Keyframe> list = customKeyframes.get(propertyKey.trim());
        if (list != null) Collections.sort(list);
    }

    /** Returns the keyframe of a property at a time, or {@code null} if there is none. */
    public Keyframe findKeyframeAt(PropertyType property, double timeMs) {
        List<Keyframe> list = keyframesFor(property);
        if (list == null || list.isEmpty()) return null;
        int index = lowerBound(list, timeMs - KEYFRAME_TIME_EPSILON_MS);
        if (index >= list.size()) return null;
        Keyframe keyframe = list.get(index);
        return Math.abs(keyframe.getTimeMs() - timeMs) <= KEYFRAME_TIME_EPSILON_MS ? keyframe : null;
    }

    /** Returns whether a property is animated. */
    public boolean hasKeyframes(PropertyType property) {
        List<Keyframe> list = keyframesFor(property);
        return list != null && !list.isEmpty();
    }

    /** Returns whether a custom property is animated. */
    public boolean hasCustomKeyframes(String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return false;
        List<Keyframe> list = customKeyframes.get(propertyKey.trim());
        return list != null && !list.isEmpty();
    }

    /** Returns the properties that have keyframes. This is a live view. */
    public Iterable<PropertyType> getAnimatedProperties() {
        return animatedProperties;
    }

    /** Returns the custom properties that have keyframes. This is a live view. */
    public Iterable<String> getAnimatedCustomProperties() {
        return customKeyframes.keySet();
    }

    /**
     * Returns the value of a property at a time. Before the first and after the last keyframe, that keyframe's
     * value holds. A property without keyframes has its default value.
     *
     * @param property the property; {@code null} gives 0
     * @param timeMs time in milliseconds; {@code NaN} gives the default value
     */
    public double getValueAt(PropertyType property, double timeMs) {
        if (property == null) return 0.0;
        return interpolateKeyframed(
            property.ordinal(), keyframes[property.ordinal()], timeMs, property.getDefaultValue());
    }

    /**
     * Returns the value of a custom property at a time, or the default if it has no keyframes. As with built-in
     * properties, the first and last value hold outside of the keyframes.
     */
    public double getCustomValueAt(String propertyKey, double timeMs, double defaultValue) {
        if (propertyKey == null || propertyKey.isBlank()) return defaultValue;
        return interpolate(customKeyframes.get(propertyKey.trim()), timeMs, defaultValue);
    }

    /** Returns the time of the last keyframe of any property, or 0 if there are none. */
    public double getMaxTimeMs() {
        double max = 0;
        for (PropertyType property : animatedProperties) {
            List<Keyframe> list = keyframes[property.ordinal()];
            for (Keyframe kf : list) {
                if (kf.getTimeMs() > max) max = kf.getTimeMs();
            }
        }
        for (List<Keyframe> list : customKeyframes.values()) {
            for (Keyframe kf : list) {
                if (kf.getTimeMs() > max) max = kf.getTimeMs();
            }
        }
        return max;
    }

    /** Returns a copy with its own keyframes. */
    public EntityTrack copy() {
        return copyAs(entityName);
    }

    EntityTrack copyAs(String name) {
        EntityTrack copy = new EntityTrack(name);
        copy.parentGroupName = parentGroupName;
        copy.expanded = expanded;
        copy.visible = visible;
        copy.locked = locked;
        copy.layerOrder = layerOrder;
        for (PropertyType property : animatedProperties) {
            List<Keyframe> copyList = new ArrayList<>();
            for (Keyframe kf : keyframes[property.ordinal()]) copyList.add(kf.copy());
            copy.keyframes[property.ordinal()] = copyList;
            copy.animatedProperties.add(property);
        }
        for (Map.Entry<String, List<Keyframe>> entry : customKeyframes.entrySet()) {
            List<Keyframe> copyList = new ArrayList<>();
            for (Keyframe kf : entry.getValue()) copyList.add(kf.copy());
            copy.customKeyframes.put(entry.getKey(), copyList);
        }
        return copy;
    }

    /**
     * Creates the table with a place for the keyframes of each property. Java can't create arrays of a generic
     * type directly.
     */
    @SuppressWarnings("unchecked")
    private static List<Keyframe>[] newKeyframeTable() {
        return (List<Keyframe>[]) new List<?>[PROPERTY_TYPES.length];
    }

    /** Returns the keyframes of a property, or {@code null} if it has none. */
    private List<Keyframe> keyframesFor(PropertyType property) {
        return property != null ? keyframes[property.ordinal()] : null;
    }

    /** Returns the value of a list of keyframes at a time by searching for the position. */
    private static double interpolate(List<Keyframe> list, double timeMs, double defaultValue) {
        if (list == null || list.isEmpty()) return defaultValue;
        if (Double.isNaN(timeMs)) return defaultValue;
        if (timeMs <= list.get(0).getTimeMs()) return list.get(0).getValue();
        if (timeMs >= list.get(list.size() - 1).getTimeMs()) return list.get(list.size() - 1).getValue();

        int nextIndex = lowerBound(list, timeMs);
        return interpolateSegment(list, nextIndex, timeMs);
    }

    /**
     * Returns the value of a property at a time like {@link #interpolate}, but tries the position of the last
     * call first. It moves on by a few keyframes at most; after a jump, a step back or a change of the
     * keyframes that makes the position wrong, it searches again.
     */
    private double interpolateKeyframed(int propertyIndex, List<Keyframe> list, double timeMs, double defaultValue) {
        if (list == null || list.isEmpty()) return defaultValue;
        if (Double.isNaN(timeMs)) return defaultValue;
        double previousSampleTime = interpolationSampleTimes[propertyIndex];
        interpolationSampleTimes[propertyIndex] = timeMs;
        int size = list.size();
        if (timeMs <= list.get(0).getTimeMs()) {
            interpolationNextIndices[propertyIndex] = Math.min(1, size);
            return list.get(0).getValue();
        }
        if (timeMs >= list.get(size - 1).getTimeMs()) {
            interpolationNextIndices[propertyIndex] = size;
            return list.get(size - 1).getValue();
        }

        int nextIndex = interpolationNextIndices[propertyIndex];
        boolean canReuseInterval = timeMs >= previousSampleTime
            && timeMs - previousSampleTime <= MAX_CACHED_TIME_ADVANCE_MS;
        if (canReuseInterval && nextIndex > 0 && nextIndex < size) {
            Keyframe previous = list.get(nextIndex - 1);
            Keyframe next = list.get(nextIndex);
            if (timeMs >= previous.getTimeMs() && timeMs <= next.getTimeMs()) {
                return interpolateSegment(previous, next, timeMs);
            }
            if (timeMs > next.getTimeMs()) {
                int advances = 0;
                do {
                    nextIndex++;
                    advances++;
                } while (advances < MAX_CACHED_INDEX_ADVANCE
                    && nextIndex < size
                    && list.get(nextIndex).getTimeMs() < timeMs);
                if (nextIndex < size && list.get(nextIndex).getTimeMs() >= timeMs) {
                    interpolationNextIndices[propertyIndex] = nextIndex;
                    return interpolateSegment(list, nextIndex, timeMs);
                }
            }
        }

        nextIndex = lowerBound(list, timeMs);
        interpolationNextIndices[propertyIndex] = nextIndex;
        return interpolateSegment(list, nextIndex, timeMs);
    }

    /**
     * Returns the value between a keyframe and the one before it.
     *
     * @param nextIndex index of the later keyframe, at least 1
     */
    private static double interpolateSegment(List<Keyframe> list, int nextIndex, double timeMs) {
        Keyframe k0 = list.get(nextIndex - 1);
        Keyframe k1 = list.get(nextIndex);
        return interpolateSegment(k0, k1, timeMs);
    }

    /**
     * Returns the value between two keyframes. The easing and the interpolation are those of the second one. If
     * they are practically at the same time, its value is returned.
     */
    private static double interpolateSegment(Keyframe k0, Keyframe k1, double timeMs) {
        double span = k1.getTimeMs() - k0.getTimeMs();
        if (span < 0.001) return k1.getValue();
        double t = (timeMs - k0.getTimeMs()) / span;
        double easedT = com.jvn.core.animation.Easing.applyInterpolation(
            k1.getEasingSpec(), k1.getInterpolation(), t);
        return k0.getValue() + (k1.getValue() - k0.getValue()) * easedT;
    }

    /**
     * Returns the index of the first keyframe that isn't before a time, or the size of the list if there is
     * none.
     */
    private static int lowerBound(List<Keyframe> list, double timeMs) {
        int low = 0;
        int high = list.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (list.get(mid).getTimeMs() < timeMs) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
