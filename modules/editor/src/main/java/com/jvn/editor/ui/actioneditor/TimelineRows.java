package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides which rows the timeline shows and where. At the top is the camera, then the selected group, if any, and then all
 * entities. Each has a header, followed by its expressions and its properties.
 *
 * <p>Animated properties are always shown. For the selected target, the property that is being edited is shown too, or all of
 * its properties if the user wants that.
 *
 * <p>This class only reads the project, and keeps nothing between calls. {@link TimelinePanel} asks for the rows whenever it
 * draws or looks for what is under the mouse.
 */
final class TimelineRows {
    static final double ROW_HEIGHT = 24;
    /** Height of the ruler above the rows. */
    static final double HEADER_HEIGHT = 30;
    /** Empty space below the last row, where cues are drawn. */
    private static final double SPACE_BELOW = 50;
    private static final String CAMERA_LABEL = "Runtime Camera / Frame";
    private static final List<PropertyType> GROUP_PROPERTIES = List.of(
        PropertyType.X,
        PropertyType.Y,
        PropertyType.Z,
        PropertyType.PIVOT_X,
        PropertyType.PIVOT_Y,
        PropertyType.ROTATION,
        PropertyType.SCALE_X,
        PropertyType.SCALE_Y,
        PropertyType.MIRROR_X,
        PropertyType.ALPHA,
        PropertyType.VISIBILITY,
        PropertyType.MATRIX_MXX,
        PropertyType.MATRIX_MXY,
        PropertyType.MATRIX_MYX,
        PropertyType.MATRIX_MYY,
        PropertyType.MATRIX_TX,
        PropertyType.MATRIX_TY,
        PropertyType.BLUR);
    private static final List<PropertyType> CAMERA_PROPERTIES = List.of(
        PropertyType.CAMERA_X,
        PropertyType.CAMERA_Y,
        PropertyType.CAMERA_ZOOM,
        PropertyType.CAMERA_DOF_FOCUS,
        PropertyType.CAMERA_DOF_STRENGTH,
        PropertyType.CAMERA_DOF_MAX_BLUR);

    /**
     * What the user has selected.
     *
     * @param target name of an entity or group or of the camera, or {@code null} for nothing
     * @param group whether the target is a group
     * @param property property that is being edited, or {@code null}
     * @param showAll whether to show all properties of the target
     */
    record Selection(String target, boolean group, PropertyType property, boolean showAll) {
        /** Returns whether an entity is selected, and not a group of the same name. */
        boolean isEntity(String name) {
            return !group && name.equals(target);
        }
    }

    private final AnimationProject project;

    /** Creates the rows of a project. Changes of the project show with the next call. */
    TimelineRows(AnimationProject project) {
        this.project = project;
    }

    /**
     * Returns all rows from top to bottom, including those outside of the visible part.
     *
     * @param scrollY how many pixels are scrolled out of view at the top
     */
    List<TimelineRow> build(Selection selection, double scrollY) {
        Builder rows = new Builder(HEADER_HEIGHT - scrollY, selection);
        rows.add(runtimeCameraTrack(false), TimelinePanel.RUNTIME_CAMERA_TARGET, CAMERA_LABEL, false, true,
            selection.isEntity(TimelinePanel.RUNTIME_CAMERA_TARGET), CAMERA_PROPERTIES);

        EntityGroup group = selection.group() && selection.target() != null ? project.getGroup(selection.target()) : null;
        if (group != null && group.getGroupTrack() != null) {
            rows.add(group.getGroupTrack(), selection.target(), "[Group] " + selection.target(), true, false, true,
                GROUP_PROPERTIES);
        }
        EntityTrack camera = runtimeCameraTrack(false);
        for (EntityTrack track : project.getTracks()) {
            if (track == null || track == camera) continue;
            String name = track.getEntityName();
            rows.add(track, name, name, false, false, selection.isEntity(name), List.of(PropertyType.values()));
        }
        return rows.rows;
    }

    /** Returns the height of the ruler, all rows and the space below them in pixels. */
    double contentHeight(Selection selection) {
        return HEADER_HEIGHT + build(selection, 0).size() * ROW_HEIGHT + SPACE_BELOW;
    }

    /**
     * Returns the track with the camera's keyframes. Older projects can have them on the track of an entity.
     *
     * @param createIfMissing whether to add a track for the camera if there is none
     * @return the track, or {@code null}
     */
    EntityTrack runtimeCameraTrack(boolean createIfMissing) {
        EntityTrack dedicated = project.getTrack(TimelinePanel.RUNTIME_CAMERA_TARGET);
        if (dedicated != null) return dedicated;
        for (EntityTrack track : project.getTracks()) {
            if (track == null) continue;
            if (track.hasKeyframes(PropertyType.CAMERA_X)
                || track.hasKeyframes(PropertyType.CAMERA_Y)
                || track.hasKeyframes(PropertyType.CAMERA_ZOOM)) {
                return track;
            }
        }
        return createIfMissing ? project.getOrCreateTrack(TimelinePanel.RUNTIME_CAMERA_TARGET) : null;
    }

    /** Returns the properties that the user can animate for a target, as a new array. */
    static PropertyType[] editableProperties(boolean camera, boolean group) {
        if (camera) return CAMERA_PROPERTIES.toArray(PropertyType[]::new);
        return group ? GROUP_PROPERTIES.toArray(PropertyType[]::new) : PropertyType.values();
    }

    /** Returns the expression changes of an entity. Those of a character also belong to each of its layers. */
    List<EditorEventCue> expressionCues(String entityName) {
        if (entityName == null || entityName.isBlank()) return List.of();
        return project.getEditorEventCues().stream()
            .filter(TimelineRows::isExpressionCue)
            .filter(cue -> expressionTargetMatchesEntity(cue.getPayloadValue("target"), entityName))
            .toList();
    }

    /** Returns whether one of the rows shows a cue, so that it needs no marker of its own. */
    static boolean showsExpression(List<TimelineRow> rows, EditorEventCue cue) {
        return isExpressionCue(cue) && rows.stream().anyMatch(row ->
            row.expression() && expressionTargetMatchesEntity(cue.getPayloadValue("target"), row.selectionName()));
    }

    /**
     * Returns whether an expression change is about an entity: if the target is the entity itself or the character that it
     * is a layer of, as in {@code hero} and {@code hero_eyes}.
     */
    static boolean expressionTargetMatchesEntity(String target, String entityName) {
        if (target == null || target.isBlank() || entityName == null || entityName.isBlank()) return false;
        String cleanTarget = target.trim();
        String cleanEntity = entityName.trim();
        return cleanEntity.equals(cleanTarget)
            || cleanEntity.startsWith(cleanTarget + "_")
            || cleanEntity.startsWith(cleanTarget + ".")
            || cleanEntity.startsWith(cleanTarget + ":");
    }

    private static boolean isExpressionCue(EditorEventCue cue) {
        return cue != null && "expression".equalsIgnoreCase(cue.getType());
    }

    /** Collects rows and places each below the one before. */
    private final class Builder {
        private final List<TimelineRow> rows = new ArrayList<>();
        private final Selection selection;
        private double y;

        Builder(double y, Selection selection) {
            this.y = y;
            this.selection = selection;
        }

        /** Adds a target with its header, its expressions if it is an entity, and its properties. */
        void add(EntityTrack track, String name, String label, boolean group, boolean camera, boolean selected,
                 List<PropertyType> properties) {
            row(track, name, label, group, camera, null, false);
            if (!group && !camera && showsExpressions(name, selected)) {
                row(track, name, "Expression", false, false, null, true);
            }
            for (PropertyType property : properties) {
                if (camera != property.isCameraProperty()) continue;
                boolean animated = track != null && track.hasKeyframes(property);
                if (animated || selected && (selection.showAll() || property == selection.property())) {
                    row(track, name, property.getDisplayName(), group, camera, property, false);
                }
            }
        }

        private void row(EntityTrack track, String name, String label, boolean group, boolean camera,
                         PropertyType property, boolean expression) {
            rows.add(new TimelineRow(track, name, label, group, camera, property, expression, y, ROW_HEIGHT));
            y += ROW_HEIGHT;
        }

        private boolean showsExpressions(String entityName, boolean selected) {
            if (selected && selection.showAll()) return true;
            if (entityName == null || entityName.isBlank()) return false;
            return project.getEditorEventCues().stream()
                .filter(TimelineRows::isExpressionCue)
                .map(cue -> cue.getPayloadValue("target"))
                .anyMatch(target -> entityName.equals(target == null ? "" : target.trim()));
        }
    }
}
