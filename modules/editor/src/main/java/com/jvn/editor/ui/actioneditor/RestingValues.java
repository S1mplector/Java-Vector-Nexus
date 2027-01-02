package com.jvn.editor.ui.actioneditor;

/**
 * Finds out which value a property of an entity has in the game before a timeline starts, as far as the project knows
 * it. {@link CodeExporter} uses this to leave out actions that wouldn't change anything.
 *
 * <p>The values come from the scene that the project was made in. Position, depth, pivot, opacity and visibility are
 * in each {@link AnimationProject.SceneEntitySnapshot}; rotation and scale are only in the project's initial values.
 */
final class RestingValues {
    private RestingValues() {}

    /**
     * Returns the value in the form in which timeline code has it, so that positions are relative to
     * {@link AnimationProject.SceneEntitySnapshot#runtimeBaseX()} and {@code runtimeBaseY()}.
     *
     * @param project project with the scene; {@code null} for the camera, whose state isn't recorded
     * @param entity name of the entity
     * @return the value, or {@code null} if it isn't known. This is the case for entities that aren't in the scene, and
     *     for properties such as blur, which an earlier timeline of the story can have changed without the project
     *     recording it
     */
    static Double inCode(AnimationProject project, String entity, PropertyType property) {
        if (project == null) return null;
        AnimationProject.SceneEntitySnapshot snapshot = project.getSceneEntitySnapshot(entity);
        if (snapshot == null) return null;
        return switch (property) {
            case X -> snapshot.x() - snapshot.runtimeBaseX();
            case Y -> snapshot.y() - snapshot.runtimeBaseY();
            case Z -> snapshot.z();
            case PIVOT_X -> snapshot.originX();
            case PIVOT_Y -> snapshot.originY();
            case ALPHA -> snapshot.alpha();
            case VISIBILITY -> snapshot.visible() ? 1.0 : 0.0;
            case ROTATION, SCALE_X, SCALE_Y -> project.getInitialSnapshotValue(entity, property);
            default -> null;
        };
    }
}
