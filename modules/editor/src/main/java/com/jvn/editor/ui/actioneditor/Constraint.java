package com.jvn.editor.ui.actioneditor;

import java.util.Objects;

/**
 * Makes the position, rotation or scale of an entity depend on another entity. Constraints are applied to the
 * result of the keyframes and groups, by {@link AnimationProject} for exported code and by
 * {@link ConstraintEvaluator} for the preview. An entity has at most one.
 *
 * <p>The target is given by its name, which isn't checked here. Constraints can't be changed; replace them
 * instead. Two constraints are equal if all their values are.
 */
public class Constraint {
    
    /** What the constraint does. */
    public enum Type {
        /**
         * The entity stays at a fixed offset from the target, and can turn and scale with it. Its own position
         * is ignored.
         */
        PARENT_CHILD,
        /**
         * The entity turns so that its right side points at the target. Its own rotation is ignored, and so are
         * the offset and what it inherits.
         */
        LOOK_AT
    }
    
    private final Type type;
    private final String targetEntityName;
    private final double offsetX;
    private final double offsetY;
    private final boolean inheritRotation;
    private final boolean inheritScale;
    
    /** Creates a constraint without an offset that inherits rotation and scale. */
    public Constraint(Type type, String targetEntityName) {
        this(type, targetEntityName, 0.0, 0.0, true, true);
    }
    
    /**
     * Creates a constraint.
     *
     * @param type what the constraint does
     * @param targetEntityName name of the entity to follow or look at
     * @param offsetX horizontal distance from the target in scene units, before the target's rotation
     * @param offsetY vertical distance from the target in scene units, before the target's rotation
     * @param inheritRotation whether the target's rotation is added to the entity's own
     * @param inheritScale whether the entity's own scale is multiplied by the target's
     */
    public Constraint(Type type, String targetEntityName, 
                     double offsetX, double offsetY, 
                     boolean inheritRotation, boolean inheritScale) {
        this.type = type;
        this.targetEntityName = targetEntityName;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.inheritRotation = inheritRotation;
        this.inheritScale = inheritScale;
    }
    
    /** Returns what the constraint does. */
    public Type getType() { return type; }
    /** Returns the name of the entity to follow or look at. */
    public String getTargetEntityName() { return targetEntityName; }
    /** Returns the horizontal distance from the target. It turns with the target but isn't scaled with it. */
    public double getOffsetX() { return offsetX; }
    /** Returns the vertical distance from the target. It turns with the target but isn't scaled with it. */
    public double getOffsetY() { return offsetY; }
    /** Returns whether the target's rotation is added to the entity's own. */
    public boolean isInheritRotation() { return inheritRotation; }
    /** Returns whether the entity's own scale is multiplied by the target's. */
    public boolean isInheritScale() { return inheritScale; }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Constraint that)) return false;
        return type == that.type
            && Objects.equals(targetEntityName, that.targetEntityName)
            && Double.compare(offsetX, that.offsetX) == 0
            && Double.compare(offsetY, that.offsetY) == 0
            && inheritRotation == that.inheritRotation
            && inheritScale == that.inheritScale;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(type, targetEntityName, offsetX, offsetY, inheritRotation, inheritScale);
    }
    
    @Override
    public String toString() {
        return "Constraint{" +
            "type=" + type +
            ", target='" + targetEntityName + '\'' +
            ", offset=(" + offsetX + "," + offsetY + ")" +
            ", inheritRotation=" + inheritRotation +
            ", inheritScale=" + inheritScale +
            '}';
    }
    
    /** Returns a constraint that puts an entity exactly on another one and makes it turn and scale with it. */
    public static Constraint parentChild(String parentEntityName) {
        return new Constraint(Type.PARENT_CHILD, parentEntityName);
    }
    
    /**
     * Returns a constraint that keeps an entity at an offset from another one. See
     * {@link #Constraint(Type, String, double, double, boolean, boolean) the constructor} for the values.
     */
    public static Constraint parentChild(String parentEntityName, 
                                         double offsetX, double offsetY,
                                         boolean inheritRotation, boolean inheritScale) {
        return new Constraint(Type.PARENT_CHILD, parentEntityName, 
                           offsetX, offsetY, inheritRotation, inheritScale);
    }
    
    /** Returns a constraint that turns an entity towards another one. */
    public static Constraint lookAt(String targetEntityName) {
        return new Constraint(Type.LOOK_AT, targetEntityName);
    }
}
