package com.jvn.editor.ui.actioneditor;

import java.util.Objects;

/**
 * A named point on an entity, such as an elbow or a wrist. Anchors can be used as rotation centers or as
 * attachment points for other entities. An entity has only one pivot but can have any number of anchors, which
 * {@link AnimationProject} keeps by entity and name.
 *
 * <p>Anchors can't be changed; to move one, replace it by another with the same name. Two anchors are equal if
 * all their values are.
 */
public class Anchor {
    
    private final String name;
    private final double x;
    private final double y;
    private final boolean isRelative; // true = normalized (0-1), false = world pixels
    
    /** Creates a relative anchor, whose position is a fraction of the entity's size. */
    public Anchor(String name, double x, double y) {
        this(name, x, y, true);
    }
    
    /**
     * Creates an anchor. The values are stored as they are, without any check.
     *
     * @param name name of the anchor
     * @param x horizontal position; for a relative anchor 0 is the entity's left edge and 1 its right one
     * @param y vertical position; for a relative anchor 0 is the entity's top edge and 1 its bottom one
     * @param isRelative whether the position is a fraction of the entity's size instead of pixels in the scene
     */
    public Anchor(String name, double x, double y, boolean isRelative) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.isRelative = isRelative;
    }
    
    /** Returns the name, which is unique among the anchors of an entity. */
    public String getName() { return name; }
    /** Returns the horizontal position, as a fraction or in pixels depending on {@link #isRelative()}. */
    public double getX() { return x; }
    /** Returns the vertical position, as a fraction or in pixels depending on {@link #isRelative()}. */
    public double getY() { return y; }
    /**
     * Returns whether the position is a fraction of the entity's size. Otherwise it is in pixels of the scene
     * and doesn't follow the entity.
     */
    public boolean isRelative() { return isRelative; }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Anchor that)) return false;
        return Objects.equals(name, that.name)
            && Double.compare(x, that.x) == 0
            && Double.compare(y, that.y) == 0
            && isRelative == that.isRelative;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(name, x, y, isRelative);
    }
    
    @Override
    public String toString() {
        return "Anchor{" +
            "name='" + name + '\'' +
            ", x=" + x +
            ", y=" + y +
            ", isRelative=" + isRelative +
            '}';
    }
    
    /** Returns an anchor whose position is a fraction of the entity's size, so that it follows the entity. */
    public static Anchor relative(String name, double x, double y) {
        return new Anchor(name, x, y, true);
    }
    
    /** Returns an anchor at a fixed position in the scene, in pixels. */
    public static Anchor world(String name, double x, double y) {
        return new Anchor(name, x, y, false);
    }
}
