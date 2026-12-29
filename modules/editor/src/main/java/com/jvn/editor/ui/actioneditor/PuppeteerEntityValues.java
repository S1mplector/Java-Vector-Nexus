package com.jvn.editor.ui.actioneditor;

import java.util.LinkedHashMap;
import java.util.Map;

import com.jvn.core.graphics.Camera2D;
import com.jvn.core.scene2d.Entity2D;
import com.jvn.core.scene2d.Label2D;
import com.jvn.core.scene2d.Panel2D;
import com.jvn.core.scene2d.Sprite2D;
import com.jvn.core.scene2d.SpriteAnimation2D;

/**
 * Reads and sets values of scene entities and the camera by the properties of a timeline.
 *
 * <p>An entity's class decides which properties it really has. Only some have an opacity or a size, so the
 * methods here hide these differences from {@link PuppeteerWindow} and from the classes that replay timelines.
 * They also take and restore the starting values of blur, brightness, matrices and custom properties, so that a
 * preview can return to them after showing an animation.
 *
 * <p>All methods are static and nothing is stored here. They work on the scene of the preview, so call them on
 * its thread.
 */
final class PuppeteerEntityValues {
    private PuppeteerEntityValues() {}

    /** Returns the default of a registered property of the camera or of entities, or 0 if it is unknown. */
    static double defaultCustomPropertyValue(boolean camera, String propertyKey) {
        if (propertyKey == null || propertyKey.isBlank()) return 0.0;
        if (camera) {
            var definition = Camera2D.getAnimatableProperty(propertyKey);
            return definition != null ? definition.getDefaultValue() : 0.0;
        }
        var definition = Entity2D.getAnimatableProperty(propertyKey);
        return definition != null ? definition.getDefaultValue() : 0.0;
    }

    /**
     * Sets the opacity of a sprite, animation, label or panel. Other entities have none, and nothing happens
     * for them. For a panel this is the opacity of its fill.
     *
     * <p>{@link #getEntityAlpha} knows fewer kinds of entity: it returns 1 for panels and animations, whatever
     * was set here.
     */
    static void setEntityAlpha(Entity2D entity, double alpha) {
        if (entity instanceof Sprite2D s) s.setAlpha(alpha);
        else if (entity instanceof SpriteAnimation2D a) a.setAlpha(alpha);
        else if (entity instanceof Label2D l)
            l.setColor(l.getColorR(), l.getColorG(), l.getColorB(), alpha);
        else if (entity instanceof Panel2D p)
            p.setFill(p.getFillR(), p.getFillG(), p.getFillB(), alpha);
    }

    /** Returns width and height of a sprite or panel, each at least 1. Other entities count as 1 by 1. */
    static double[] entityVisualSize(Entity2D entity) {
        if (entity instanceof Sprite2D sprite) {
            return new double[] { Math.max(1.0, sprite.getWidth()), Math.max(1.0, sprite.getHeight()) };
        }
        if (entity instanceof Panel2D panel) {
            return new double[] { Math.max(1.0, panel.getWidth()), Math.max(1.0, panel.getHeight()) };
        }
        return new double[] { 1.0, 1.0 };
    }

    /** Returns the horizontal pivot as a fraction of the entity's width. */
    static double getEntityPivotX(Entity2D entity) {
        return entity.getOriginX();
    }

    /** Returns the vertical pivot as a fraction of the entity's height. */
    static double getEntityPivotY(Entity2D entity) {
        return entity.getOriginY();
    }

    /** Sets the pivot, limited to 0 to 1. */
    static void setEntityPivot(Entity2D entity, double pivotX, double pivotY) {
        entity.setOrigin(AnimationProject.clamp01(pivotX), AnimationProject.clamp01(pivotY));
    }

    /**
     * Returns the track's value at a time. A track without keyframes gives the property's default, not {@code
     * fallback}, which only stands in for a missing track or a value that isn't finite.
     */
    static double valueAtTimeOrFallback(EntityTrack track, PropertyType property, double timeMs, double fallback) {
        if (track == null || property == null) return fallback;
        Keyframe key = track.findKeyframeAt(property, timeMs);
        if (key != null && Double.isFinite(key.getValue())) return key.getValue();
        double value = track.getValueAt(property, timeMs);
        return Double.isFinite(value) ? value : fallback;
    }

    /** Returns the entity's current value of a property, or the property's default without an entity. */
    static double fallbackPropertyValue(Entity2D entity, PropertyType property) {
        if (property == null) return 0.0;
        if (entity == null) return property.getDefaultValue();
        if (property == PropertyType.X) return entity.getX();
        if (property == PropertyType.Y) return entity.getY();
        if (property == PropertyType.Z) return entity.getZ();
        if (property == PropertyType.PIVOT_X) return getEntityPivotX(entity);
        if (property == PropertyType.PIVOT_Y) return getEntityPivotY(entity);
        if (property == PropertyType.ROTATION) return entity.getRotationDeg();
        if (property == PropertyType.SCALE_X) return entity.getScaleX();
        if (property == PropertyType.SCALE_Y) return entity.getScaleY();
        if (property == PropertyType.ALPHA) return getEntityAlpha(entity);
        if (property == PropertyType.VISIBILITY) return entity.isVisible() ? 1.0 : 0.0;
        if (property == PropertyType.MATRIX_MXX) return entity.getMatrixMxx();
        if (property == PropertyType.MATRIX_MXY) return entity.getMatrixMxy();
        if (property == PropertyType.MATRIX_MYX) return entity.getMatrixMyx();
        if (property == PropertyType.MATRIX_MYY) return entity.getMatrixMyy();
        if (property == PropertyType.MATRIX_TX) return entity.getMatrixTx();
        if (property == PropertyType.MATRIX_TY) return entity.getMatrixTy();
        if (property == PropertyType.BLUR) return entity.getBlurRadius();
        if (property == PropertyType.BRIGHTNESS) return entity.getBrightness();
        return property.getDefaultValue();
    }

    /**
     * Returns the opacity of a sprite or label, and 1 for all other entities. That includes panels and
     * animations, although {@link #setEntityAlpha} can change theirs.
     */
    static double getEntityAlpha(Entity2D entity) {
        if (entity instanceof Sprite2D s) return s.getAlpha();
        if (entity instanceof Label2D l) return l.getAlpha();
        return 1.0;
    }

    /** Returns the entity's registered and custom properties by name, to be restored later. */
    static Map<String, Double> captureEntityCustomPropertyBaseline(Entity2D entity) {
        Map<String, Double> values = new LinkedHashMap<>();
        if (entity == null) return values;
        for (var definition : Entity2D.animatableProperties()) {
            if (definition == null) continue;
            values.put(definition.getKey(), definition.getValue(entity));
        }
        values.putAll(entity.getCustomPropertiesView());
        return values;
    }

    /** Returns the camera's registered and custom properties by name, to be restored later. */
    static Map<String, Double> captureCameraCustomPropertyBaseline(Camera2D camera) {
        Map<String, Double> values = new LinkedHashMap<>();
        if (camera == null) return values;
        for (var definition : Camera2D.animatableProperties()) {
            if (definition == null) continue;
            values.put(definition.getKey(), definition.getValue(camera));
        }
        values.putAll(camera.getCustomPropertiesView());
        return values;
    }

    /** Resets the entity's matrices, blur, brightness and custom properties, then applies the captured ones. */
    static void restoreEntityCustomPropertyBaseline(
        Entity2D entity,
        Map<String, Double> baseline
    ) {
        if (entity == null) return;
        entity.resetSupplementalTransform();
        entity.resetColorMatrix();
        entity.setBlurRadius(0.0);
        entity.setBrightness(1.0);
        entity.clearCustomProperties();
        if (baseline == null) return;
        for (Map.Entry<String, Double> entry : baseline.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            entity.applyCustomProperty(entry.getKey(), entry.getValue());
        }
    }

    /** Resets the camera's depth of field and custom properties, then applies the captured ones. */
    static void restoreCameraCustomPropertyBaseline(
        Camera2D camera,
        Map<String, Double> baseline
    ) {
        if (camera == null) return;
        camera.setFocusDepth(0.0);
        camera.setDepthOfFieldStrength(0.0);
        camera.setDepthOfFieldMaxBlur(0.0);
        camera.clearCustomProperties();
        if (baseline == null) return;
        for (Map.Entry<String, Double> entry : baseline.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            camera.applyCustomProperty(entry.getKey(), entry.getValue());
        }
    }
}
