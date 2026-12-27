package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.scene2d.Label2D;
import com.jvn.core.scene2d.Sprite2D;
import org.junit.jupiter.api.Test;

/** Values that Puppeteer reads from entities and puts back after a preview. */
class PuppeteerEntityValuesTest {
    @Test void customPropertiesAreRestoredAndNewOnesRemoved() {
        var sprite = new Sprite2D("a.png", 30, 40);
        sprite.applyCustomProperty("mood", 2);
        var before = PuppeteerEntityValues.captureEntityCustomPropertyBaseline(sprite);
        sprite.applyCustomProperty("mood", 9);
        sprite.applyCustomProperty("extra", 1);
        sprite.setBlurRadius(5);
        PuppeteerEntityValues.restoreEntityCustomPropertyBaseline(sprite, before);
        assertEquals(2, sprite.readCustomProperty("mood"));
        assertEquals(0, sprite.readCustomProperty("extra"));
        assertEquals(0, sprite.getBlurRadius());
    }

    @Test void valuesComeFromTheEntityOrThePropertysDefault() {
        var label = new Label2D("text");
        PuppeteerEntityValues.setEntityAlpha(label, 0.25);
        assertEquals(0.25, PuppeteerEntityValues.fallbackPropertyValue(label, PropertyType.ALPHA));
        assertEquals(PropertyType.SCALE_X.getDefaultValue(),
            PuppeteerEntityValues.fallbackPropertyValue(null, PropertyType.SCALE_X));
        assertArrayEquals(new double[]{1, 1}, PuppeteerEntityValues.entityVisualSize(label));
    }
}
