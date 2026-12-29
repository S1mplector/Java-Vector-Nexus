package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The selected keyframes of the timeline, and operations that change the times of all of them together.
 * {@link TimelinePanel} and {@link GraphEditorPanel} share one instance.
 *
 * <p>A selected keyframe is remembered by the object itself and not by its index, so it stays selected while a
 * drag changes the order of its track. Keyframes that are deleted or replaced by copies, as when undoing, have
 * to be deselected by the caller.
 *
 * <p>The operations change {@link Keyframe}s directly and bypass the command history. Times are never negative.
 * {@code snap} is the grid in milliseconds to which new times are rounded; 0 or less leaves them as they are.
 */
public class KeyframeSelectionModel {

    /**
     * A selected keyframe with the entity or group and the property it belongs to. Two references are equal
     * only if they mean the same keyframe object, even if another one has the same time and value.
     */
    public static final class KeyframeRef {
        private final String entityName;
        private final PropertyType property;
        private final Keyframe keyframe;

        /**
         * Creates a reference.
         *
         * @param entityName name of the entity, or of the group for a group's track
         * @param property property that is animated
         * @param keyframe the keyframe
         */
        public KeyframeRef(String entityName, PropertyType property, Keyframe keyframe) {
            this.entityName = entityName;
            this.property = property;
            this.keyframe = keyframe;
        }

        /** Returns the name of the entity or group. */
        public String entityName() { return entityName; }
        /** Returns the property that is animated. */
        public PropertyType property() { return property; }
        /** Returns the keyframe itself, not a copy. */
        public Keyframe keyframe() { return keyframe; }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof KeyframeRef ref)) return false;
            return Objects.equals(entityName, ref.entityName)
                && property == ref.property
                && keyframe == ref.keyframe;
        }

        @Override
        public int hashCode() {
            return Objects.hash(entityName, property, System.identityHashCode(keyframe));
        }
    }

    /** Kinds of rows that can be hidden. Hidden ones aren't found by {@link #boxSelect}. */
    public enum ChannelCategory { TRANSFORM, CAMERA, AUDIO, EVENT }

    /**
     * Orders by time, then by entity and property. Keyframes that are still alike get a fixed but arbitrary
     * order.
     */
    private static final Comparator<KeyframeRef> ORDER_BY_TIME = Comparator
        .comparingDouble((KeyframeRef ref) -> ref.keyframe().getTimeMs())
        .thenComparing(KeyframeRef::entityName, Comparator.nullsLast(String::compareTo))
        .thenComparing(ref -> ref.property() != null ? ref.property().ordinal() : -1)
        .thenComparingInt(ref -> System.identityHashCode(ref.keyframe()));

    private final Set<KeyframeRef> selected = new LinkedHashSet<>();
    private boolean rippleRetimeEnabled = false;
    private final Set<ChannelCategory> visibleCategories = new LinkedHashSet<>();

    /** Creates an empty selection in which every category is visible. */
    public KeyframeSelectionModel() {
        Collections.addAll(visibleCategories, ChannelCategory.values());
    }

    /** Returns a reference to a keyframe, or {@code null} if there is no keyframe. */
    public static KeyframeRef ref(String entityName, PropertyType property, Keyframe keyframe) {
        return keyframe != null ? new KeyframeRef(entityName, property, keyframe) : null;
    }

    /**
     * Returns a reference to an entity's keyframe by its index, or {@code null} if it doesn't exist. Groups
     * aren't found.
     */
    public static KeyframeRef ref(AnimationProject project, String entityName, PropertyType property, int keyframeIndex) {
        if (project == null || entityName == null || property == null || keyframeIndex < 0) return null;
        EntityTrack track = project.getTrack(entityName);
        if (track == null) return null;
        List<Keyframe> keyframes = track.getKeyframes(property);
        if (keyframeIndex >= keyframes.size()) return null;
        return new KeyframeRef(entityName, property, keyframes.get(keyframeIndex));
    }

    /** Adds a keyframe to the selection. {@code null} is ignored. */
    public void select(KeyframeRef ref) {
        if (ref != null && ref.keyframe() != null) selected.add(ref);
    }

    /** Removes a keyframe from the selection, if it is in it. */
    public void deselect(KeyframeRef ref) {
        if (ref != null) selected.remove(ref);
    }

    /** Selects a keyframe, or deselects it if it is selected. {@code null} is ignored. */
    public void toggleSelect(KeyframeRef ref) {
        if (ref == null || ref.keyframe() == null) return;
        if (selected.contains(ref)) selected.remove(ref);
        else selected.add(ref);
    }

    /** Selects these keyframes instead of the current ones. {@code null} clears the selection. */
    public void replaceSelection(Iterable<KeyframeRef> refs) {
        selected.clear();
        if (refs == null) return;
        for (KeyframeRef ref : refs) {
            if (ref != null && ref.keyframe() != null) selected.add(ref);
        }
    }

    /** Deselects everything. */
    public void clearSelection() {
        selected.clear();
    }

    /** Returns whether a keyframe is selected. */
    public boolean isSelected(KeyframeRef ref) {
        return ref != null && selected.contains(ref);
    }

    /** Returns an unmodifiable view of the selection in the order in which it was made. */
    public Set<KeyframeRef> getSelected() {
        return Collections.unmodifiableSet(selected);
    }

    /** Returns the selection sorted by time, as a new list. */
    public List<KeyframeRef> getSelectedOrdered() {
        List<KeyframeRef> ordered = new ArrayList<>(selected);
        ordered.sort(ORDER_BY_TIME);
        return ordered;
    }

    /** Returns the number of selected keyframes. */
    public int getSelectionCount() {
        return selected.size();
    }

    /** Returns whether anything is selected. */
    public boolean hasSelection() {
        return !selected.isEmpty();
    }

    /** Returns the names of the entities and groups that have a selected keyframe, as a new set. */
    public Set<String> getSelectedEntityNames() {
        Set<String> names = new LinkedHashSet<>();
        for (KeyframeRef ref : selected) {
            if (ref.entityName() != null) names.add(ref.entityName());
        }
        return names;
    }

    /** Returns the time of the first selected keyframe in milliseconds, or 0 without a selection. */
    public double getMinSelectedTimeMs() {
        return getSelectedOrdered().stream()
            .mapToDouble(ref -> ref.keyframe().getTimeMs())
            .min()
            .orElse(0.0);
    }

    /** Returns the time of the last selected keyframe in milliseconds, or 0 without a selection. */
    public double getMaxSelectedTimeMs() {
        return getSelectedOrdered().stream()
            .mapToDouble(ref -> ref.keyframe().getTimeMs())
            .max()
            .orElse(0.0);
    }

    /**
     * Selects the keyframes within a range of time. Keyframes in hidden categories and those of groups aren't
     * found.
     *
     * @param project project to search; {@code null} does nothing
     * @param entityName entity to search, or {@code null} for all
     * @param startMs one end of the range in milliseconds, included
     * @param endMs other end of the range in milliseconds, included; may be the smaller one
     * @param additive whether the current selection is kept
     */
    public void boxSelect(AnimationProject project, String entityName,
                          double startMs, double endMs, boolean additive) {
        if (project == null) return;
        if (!additive) selected.clear();
        double lo = Math.min(startMs, endMs);
        double hi = Math.max(startMs, endMs);

        for (EntityTrack track : project.getTracks()) {
            if (entityName != null && !track.getEntityName().equals(entityName)) continue;
            for (PropertyType prop : PropertyType.values()) {
                if (!isCategoryVisible(prop)) continue;
                for (Keyframe keyframe : track.getKeyframes(prop)) {
                    double time = keyframe.getTimeMs();
                    if (time >= lo && time <= hi) {
                        selected.add(new KeyframeRef(track.getEntityName(), prop, keyframe));
                    }
                }
            }
        }
    }

    /** Returns whether {@link #moveSelected} also moves the keyframes after the selection. */
    public boolean isRippleRetimeEnabled() { return rippleRetimeEnabled; }
    /**
     * Sets whether {@link #moveSelected} also moves the keyframes after the selection, so that the distance to
     * them stays the same.
     */
    public void setRippleRetimeEnabled(boolean enabled) { this.rippleRetimeEnabled = enabled; }

    /**
     * Moves the selected keyframes in time. If one ends up after the end of the timeline, the timeline is
     * extended to half a second after it. With ripple retime, all keyframes of entities after the last selected
     * one move along; those of groups don't.
     *
     * @param project project that contains the keyframes; {@code null} does nothing
     * @param deltaMs how far to move in milliseconds; negative for earlier
     * @param snap grid for the new times in milliseconds
     */
    public void moveSelected(AnimationProject project, double deltaMs, double snap) {
        if (project == null || selected.isEmpty() || Math.abs(deltaMs) < 1e-9) return;

        List<KeyframeRef> refs = getSelectedOrdered();
        double latestSelectedTime = refs.stream()
            .mapToDouble(ref -> ref.keyframe().getTimeMs())
            .max()
            .orElse(Double.NEGATIVE_INFINITY);

        double maxNewTime = 0.0;
        for (KeyframeRef ref : refs) {
            double newTime = snap(ref.keyframe().getTimeMs() + deltaMs, snap);
            newTime = Math.max(0.0, newTime);
            ref.keyframe().setTimeMs(newTime);
            maxNewTime = Math.max(maxNewTime, newTime);
        }
        if (maxNewTime > project.getTotalDurationMs()) {
            double padded = Math.ceil(maxNewTime / 500.0) * 500.0;
            project.setTotalDurationMs(Math.max(padded, maxNewTime + 500));
        }

        if (rippleRetimeEnabled && Double.isFinite(latestSelectedTime)) {
            for (EntityTrack track : project.getTracks()) {
                for (PropertyType prop : PropertyType.values()) {
                    for (Keyframe keyframe : track.getKeyframes(prop)) {
                        if (containsKeyframe(track.getEntityName(), prop, keyframe)) continue;
                        if (keyframe.getTimeMs() > latestSelectedTime) {
                            double newTime = snap(keyframe.getTimeMs() + deltaMs, snap);
                            keyframe.setTimeMs(Math.max(0.0, newTime));
                        }
                    }
                    track.sortKeyframes(prop);
                }
            }
            return;
        }

        sortAffectedTracks(project);
    }

    /**
     * Changes the distances between the selected keyframes. The first one stays, and the timeline is extended
     * like in {@link #moveSelected} if necessary. At least two keyframes have to be selected.
     *
     * @param factor 2 for twice the distances; at least 0.05, and 1 if it isn't finite
     * @param snap grid for the new times in milliseconds
     */
    public void stretchSelected(AnimationProject project, double factor, double snap) {
        if (project == null || selected.size() < 2) return;
        double safeFactor = Double.isFinite(factor) ? factor : 1.0;
        safeFactor = Math.max(0.05, safeFactor);

        List<KeyframeRef> refs = getSelectedOrdered();
        double start = refs.get(0).keyframe().getTimeMs();
        double maxNewTime = 0.0;
        for (KeyframeRef ref : refs) {
            double offset = ref.keyframe().getTimeMs() - start;
            double newTime = snap(start + offset * safeFactor, snap);
            newTime = Math.max(0.0, newTime);
            ref.keyframe().setTimeMs(newTime);
            maxNewTime = Math.max(maxNewTime, newTime);
        }
        if (maxNewTime > project.getTotalDurationMs()) {
            double padded = Math.ceil(maxNewTime / 500.0) * 500.0;
            project.setTotalDurationMs(Math.max(padded, maxNewTime + 500));
        }
        sortAffectedTracks(project);
    }

    /**
     * Reverses the order of the selected keyframes in time, so that the first becomes the last. Each keeps its
     * value and easing. At least two keyframes have to be selected.
     *
     * @param snap grid for the new times in milliseconds
     */
    public void reverseSelected(AnimationProject project, double snap) {
        if (project == null || selected.size() < 2) return;
        double min = getMinSelectedTimeMs();
        double max = getMaxSelectedTimeMs();
        for (KeyframeRef ref : getSelectedOrdered()) {
            double mirrored = min + (max - ref.keyframe().getTimeMs());
            ref.keyframe().setTimeMs(Math.max(0.0, snap(mirrored, snap)));
        }
        sortAffectedTracks(project);
    }

    /**
     * Spaces the selected keyframes evenly between the first and the last, regardless of their entity and
     * property. At least three have to be selected, and they must not all be at the same time.
     *
     * @param snap grid for the new times in milliseconds
     */
    public void distributeSelected(AnimationProject project, double snap) {
        if (project == null || selected.size() < 3) return;
        List<KeyframeRef> refs = getSelectedOrdered();
        double min = refs.get(0).keyframe().getTimeMs();
        double max = refs.get(refs.size() - 1).keyframe().getTimeMs();
        double span = max - min;
        if (span < 1e-9) return;

        for (int i = 0; i < refs.size(); i++) {
            double t = min + (span * i) / (refs.size() - 1);
            refs.get(i).keyframe().setTimeMs(Math.max(0.0, snap(t, snap)));
        }
        sortAffectedTracks(project);
    }

    /** Returns an unmodifiable view of the categories that are shown. */
    public Set<ChannelCategory> getVisibleCategories() {
        return Collections.unmodifiableSet(visibleCategories);
    }

    /** Shows or hides a category. This doesn't deselect its keyframes. {@code null} is ignored. */
    public void setVisibleCategory(ChannelCategory cat, boolean visible) {
        if (cat == null) return;
        if (visible) visibleCategories.add(cat);
        else visibleCategories.remove(cat);
    }

    /** Returns whether a category is shown; {@code false} for {@code null}. */
    public boolean isCategoryVisible(ChannelCategory cat) {
        return cat != null && visibleCategories.contains(cat);
    }

    /**
     * Returns whether the category of a property is shown; {@code true} for {@code null}, which has no
     * category.
     */
    public boolean isCategoryVisible(PropertyType prop) {
        ChannelCategory cat = categorize(prop);
        return cat == null || visibleCategories.contains(cat);
    }

    /**
     * Returns the category of a property: that of the camera for its properties, otherwise {@code TRANSFORM}.
     * {@code null} has none.
     */
    public static ChannelCategory categorize(PropertyType prop) {
        if (prop == null) return null;
        if (prop.isCameraProperty()) return ChannelCategory.CAMERA;
        return ChannelCategory.TRANSFORM;
    }

    /** Returns whether a keyframe of an entity is selected. */
    private boolean containsKeyframe(String entityName, PropertyType property, Keyframe keyframe) {
        return selected.contains(new KeyframeRef(entityName, property, keyframe));
    }

    /**
     * Restores the order of the keyframes in the tracks of entities with a selected keyframe. The tracks of
     * groups aren't sorted.
     */
    private void sortAffectedTracks(AnimationProject project) {
        Set<String> entities = getSelectedEntityNames();
        for (String entity : entities) {
            EntityTrack track = project.getTrack(entity);
            if (track == null) continue;
            for (PropertyType property : PropertyType.values()) {
                track.sortKeyframes(property);
            }
        }
    }

    /** Rounds a time to the nearest step of the grid. Without a positive step it stays as it is. */
    private static double snap(double value, double snap) {
        if (!(snap > 0)) return value;
        return Math.round(value / snap) * snap;
    }
}
