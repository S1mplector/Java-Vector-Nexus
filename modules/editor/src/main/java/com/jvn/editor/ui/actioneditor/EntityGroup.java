package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A named group of entities and other groups that can be animated together through its own track. It refers to
 * its members by name.
 *
 * <p>Membership is stored twice: the group lists its members, and each member knows the name of its parent.
 * This class only changes its own side. Use the methods of {@link AnimationProject}, such as
 * {@link AnimationProject#addEntityToGroup}, to keep both in step.
 */
public class EntityGroup {
    private final String name;
    private String parentGroupName;
    private final List<String> childEntityNames = new ArrayList<>();
    private final List<String> childGroupNames = new ArrayList<>();
    private final EntityTrack groupTrack;
    private boolean expanded = true;
    private boolean locked = false;
    private int layerOrder = 0;

    /** Creates an empty group without a parent. */
    public EntityGroup(String name) {
        this.name = name;
        this.groupTrack = new EntityTrack(name);
    }

    /** Returns the group's name. */
    public String getName() { return name; }

    /** Returns the name of the group that contains this one, or {@code null}. */
    public String getParentGroupName() { return parentGroupName; }
    /** Sets the name of the containing group. This doesn't change the parent's list of members. */
    public void setParentGroupName(String parentGroupName) { this.parentGroupName = parentGroupName; }
    /** Returns whether another group contains this one. */
    public boolean hasParent() { return parentGroupName != null && !parentGroupName.isBlank(); }

    /** Returns whether the group's members are shown in the editor. */
    public boolean isExpanded() { return expanded; }
    /** Sets whether the group's members are shown in the editor. */
    public void setExpanded(boolean expanded) { this.expanded = expanded; }

    /** Returns whether the group is protected from editing. */
    public boolean isLocked() { return locked; }
    /** Sets whether the group is protected from editing. */
    public void setLocked(boolean locked) { this.locked = locked; }

    /** Returns the group's place in the drawing order. */
    public int getLayerOrder() { return layerOrder; }
    /** Sets the group's place in the drawing order. */
    public void setLayerOrder(int layerOrder) { this.layerOrder = layerOrder; }

    /** Returns the track with the group's own keyframes. */
    public EntityTrack getGroupTrack() { return groupTrack; }

    /** Returns an unmodifiable view of the names of the entities directly in the group. */
    public List<String> getChildEntityNames() { return Collections.unmodifiableList(childEntityNames); }
    /** Adds an entity by name. Blank names and names that are already in the group are ignored. */
    public void addChildEntity(String entityName) {
        if (entityName != null && !entityName.isBlank() && !childEntityNames.contains(entityName)) {
            childEntityNames.add(entityName);
        }
    }
    /** Removes an entity by name. */
    public void removeChildEntity(String entityName) { childEntityNames.remove(entityName); }

    /** Returns an unmodifiable view of the names of the groups directly in this one. */
    public List<String> getChildGroupNames() { return Collections.unmodifiableList(childGroupNames); }
    /** Adds a group by name. Blank names and names that are already in the group are ignored. */
    public void addChildGroup(String groupName) {
        if (groupName != null && !groupName.isBlank() && !childGroupNames.contains(groupName)) {
            childGroupNames.add(groupName);
        }
    }
    /** Removes a group by name. */
    public void removeChildGroup(String groupName) { childGroupNames.remove(groupName); }
    /**
     * Changes the name of a contained group and keeps its place. If the new name is already in the group, the
     * old one is only removed.
     */
    public void replaceChildGroup(String currentName, String nextName) {
        if (currentName == null || nextName == null || currentName.equals(nextName)) return;
        int index = childGroupNames.indexOf(currentName);
        if (index < 0) return;
        if (childGroupNames.contains(nextName)) {
            childGroupNames.remove(index);
            return;
        }
        childGroupNames.set(index, nextName);
    }

    /** Returns whether the group directly contains any entity or group. */
    public boolean hasChildren() {
        return !childEntityNames.isEmpty() || !childGroupNames.isEmpty();
    }

    /** Returns the time of the last keyframe on the group's own track. Its members aren't included. */
    public double getMaxTimeMs() {
        return groupTrack.getMaxTimeMs();
    }

    /** Returns a copy with its own keyframes and member lists. */
    public EntityGroup copy() {
        EntityGroup copy = new EntityGroup(name);
        copy.parentGroupName = parentGroupName;
        copy.expanded = expanded;
        copy.locked = locked;
        copy.layerOrder = layerOrder;
        copy.childEntityNames.addAll(childEntityNames);
        copy.childGroupNames.addAll(childGroupNames);
        copy.groupTrack.setExpanded(groupTrack.isExpanded());
        copy.groupTrack.setVisible(groupTrack.isVisible());
        copy.groupTrack.setLocked(groupTrack.isLocked());
        copy.groupTrack.setLayerOrder(groupTrack.getLayerOrder());
        for (PropertyType p : PropertyType.values()) {
            List<Keyframe> src = groupTrack.getKeyframes(p);
            if (!src.isEmpty()) {
                List<Keyframe> dst = new ArrayList<>();
                for (Keyframe kf : src) dst.add(kf.copy());
                copy.groupTrack.setKeyframes(p, dst);
            }
        }
        for (String customKey : groupTrack.getAnimatedCustomProperties()) {
            List<Keyframe> src = groupTrack.getCustomKeyframes(customKey);
            if (!src.isEmpty()) {
                List<Keyframe> dst = new ArrayList<>();
                for (Keyframe kf : src) dst.add(kf.copy());
                copy.groupTrack.setCustomKeyframes(customKey, dst);
            }
        }
        return copy;
    }
}
