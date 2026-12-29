package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;

import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Sprite2D;

/**
 * Changes of a pivot that keep what is on stage in place, by moving it to make up for the new pivot. Without
 * that, a rotated or scaled group would jump as soon as its pivot changes, because it turns and scales around
 * another point.
 *
 * <p>Pivots of groups are fractions of the area that the group's members cover, from 0 to 1.
 */
final class GroupPivotEdits {
    private final AnimationProject project;

    /** Creates edits for the groups of a project. */
    GroupPivotEdits(AnimationProject project) {
        this.project = project;
    }

    /**
     * The group's new position.
     *
     * @param x new x position of the group
     * @param y new y position of the group
     * @param translate whether it differs from the current one, so that keyframes are needed
     */
    record GroupPivotAdjustment(double x, double y, boolean translate) {}

    /**
     * Sets a group's pivot at a time and moves the group to make up for it. Can't be undone by the command
     * history. If the new position can't be computed, only the pivot is set.
     *
     * @param groupName name of the group
     * @param track the group's own track
     * @param timeMs time of the keyframes in milliseconds
     * @param pivotX new horizontal pivot from 0 to 1
     * @param pivotY new vertical pivot from 0 to 1
     */
    void upsertGroupPivotPreservingPose(
        String groupName,
        EntityTrack track,
        double timeMs,
        double pivotX,
        double pivotY
    ) {
        GroupPivotAdjustment adjustment = computeGroupPivotAdjustment(groupName, track, timeMs, pivotX, pivotY);
        track.upsertKeyframe(PropertyType.PIVOT_X, new Keyframe(timeMs, pivotX));
        track.upsertKeyframe(PropertyType.PIVOT_Y, new Keyframe(timeMs, pivotY));
        if (adjustment != null && adjustment.translate()) {
            track.upsertKeyframe(PropertyType.X, new Keyframe(timeMs, adjustment.x()));
            track.upsertKeyframe(PropertyType.Y, new Keyframe(timeMs, adjustment.y()));
        }
    }

    /**
     * Returns the commands that set a group's pivot at a time and move the group to make up for it. They aren't
     * run yet. The parameters are those of {@link #upsertGroupPivotPreservingPose}.
     *
     * @return two commands for the pivot, and two more if the group has to move
     */
    List<PuppeteerCommand> groupPivotPreservingCommands(
        String groupName,
        EntityTrack track,
        double timeMs,
        double pivotX,
        double pivotY
    ) {
        List<PuppeteerCommand> commands = new ArrayList<>();
        GroupPivotAdjustment adjustment = computeGroupPivotAdjustment(groupName, track, timeMs, pivotX, pivotY);
        commands.add(PuppeteerCommand.upsertKeyframe(track, PropertyType.PIVOT_X, timeMs, pivotX));
        commands.add(PuppeteerCommand.upsertKeyframe(track, PropertyType.PIVOT_Y, timeMs, pivotY));
        if (adjustment != null && adjustment.translate()) {
            commands.add(PuppeteerCommand.upsertKeyframe(track, PropertyType.X, timeMs, adjustment.x()));
            commands.add(PuppeteerCommand.upsertKeyframe(track, PropertyType.Y, timeMs, adjustment.y()));
        }
        return commands;
    }

    /**
     * Computes where the group has to be for its members to stay in place. The current scale, mirroring and
     * rotation at that time are taken into account.
     *
     * @param groupName name of the group
     * @param track the group's own track
     * @param timeMs time in milliseconds
     * @param newPivotX new horizontal pivot from 0 to 1
     * @param newPivotY new vertical pivot from 0 to 1
     * @return the new position, or null if there is no such group or the result isn't finite
     */
    GroupPivotAdjustment computeGroupPivotAdjustment(
        String groupName,
        EntityTrack track,
        double timeMs,
        double newPivotX,
        double newPivotY
    ) {
        if (groupName == null || groupName.isBlank() || track == null || project.getGroup(groupName) == null) {
            return null;
        }
        double oldPivotX = trackValueAt(track, PropertyType.PIVOT_X, timeMs);
        double oldPivotY = trackValueAt(track, PropertyType.PIVOT_Y, timeMs);
        double[] oldPivot = project.computeGroupLocalPivot(groupName, oldPivotX, oldPivotY);
        double[] newPivot = project.computeGroupLocalPivot(groupName, newPivotX, newPivotY);
        if (oldPivot == null || oldPivot.length < 2 || newPivot == null || newPivot.length < 2) {
            return null;
        }
        double dx = newPivot[0] - oldPivot[0];
        double dy = newPivot[1] - oldPivot[1];
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) return null;

        double scaleX = trackValueAt(track, PropertyType.SCALE_X, timeMs);
        if (track.hasKeyframes(PropertyType.MIRROR_X)) {
            scaleX *= mirrorFactor(track.getValueAt(PropertyType.MIRROR_X, timeMs));
        }
        double scaleY = trackValueAt(track, PropertyType.SCALE_Y, timeMs);
        double radians = Math.toRadians(trackValueAt(track, PropertyType.ROTATION, timeMs));
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double transformedDx = dx * scaleX * cos - dy * scaleY * sin;
        double transformedDy = dx * scaleX * sin + dy * scaleY * cos;
        double compensationX = transformedDx - dx;
        double compensationY = transformedDy - dy;
        if (!Double.isFinite(compensationX) || !Double.isFinite(compensationY)) return null;

        boolean translate = Math.abs(compensationX) > 1e-6 || Math.abs(compensationY) > 1e-6;
        double currentX = trackValueAt(track, PropertyType.X, timeMs);
        double currentY = trackValueAt(track, PropertyType.Y, timeMs);
        return new GroupPivotAdjustment(currentX + compensationX, currentY + compensationY, translate);
    }

    /**
     * Returns the track's value at a time, or the property's default if it has no keyframes. A missing track or
     * property gives 0.
     */
    static double trackValueAt(EntityTrack track, PropertyType property, double timeMs) {
        if (track == null || property == null) return 0.0;
        return track.hasKeyframes(property)
            ? track.getValueAt(property, timeMs)
            : property.getDefaultValue();
    }

    /**
     * Returns the horizontal scale of a mirror value: 1 for 0, -1 for 1, and a turn in between. It is 0 in the
     * middle, where the picture is seen from the side. Values outside of 0 to 1 are limited, and those that
     * aren't finite count as 0.
     */
    static double mirrorFactor(double mirrorX) {
        if (!Double.isFinite(mirrorX)) return 1.0;
        return Math.cos(AnimationProject.clamp01(mirrorX) * Math.PI);
    }

    /**
     * Computes how far an entity has to move to stay visually in place when its pivot changes. Pivots are
     * fractions of the entity's size; an entity that isn't a sprite counts as 1 by 1.
     *
     * @param entity entity with its current scale and rotation; {@code null} gives no movement
     * @param newPX new horizontal pivot
     * @param newPY new vertical pivot
     * @param oldPX current horizontal pivot
     * @param oldPY current vertical pivot
     * @return x and y to add to the entity's position
     */
    static double[] pivotCompensation(Entity2D entity,
                                               double newPX, double newPY,
                                               double oldPX, double oldPY) {
        if (entity == null) return new double[]{0.0, 0.0};
        double w = 1.0, h = 1.0;
        if (entity instanceof Sprite2D sp) {
            w = Math.max(1.0, sp.getWidth());
            h = Math.max(1.0, sp.getHeight());
        }
        double scaleX  = entity.getScaleX();
        double scaleY  = entity.getScaleY();
        double rotRad  = Math.toRadians(entity.getRotationDeg());
        double cos     = Math.cos(rotRad);
        double sin     = Math.sin(rotRad);
        double dx      = (newPX - oldPX) * w * scaleX;
        double dy      = (newPY - oldPY) * h * scaleY;
        return new double[]{dx * cos - dy * sin, dx * sin + dy * cos};
    }
}
