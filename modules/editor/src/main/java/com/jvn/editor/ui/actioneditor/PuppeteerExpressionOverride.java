package com.jvn.editor.ui.actioneditor;

import com.jvn.core.scene2d.Sprite2D;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers and restores the images of sprites, so that an expression can be previewed without changing the
 * project. It keeps no state itself: the caller holds the list from {@link #snapshot} and passes it to
 * {@link #revert}.
 */
public final class PuppeteerExpressionOverride {

    /**
     * What a sprite looked like before the preview.
     *
     * @param sprite the sprite itself, not a copy
     * @param imagePath its image
     * @param visible whether it was shown
     */
    public record SpriteSnapshot(Sprite2D sprite, String imagePath, boolean visible) {}

    /**
     * Records the image and visibility of each sprite. {@code null} sprites are skipped, and a {@code null}
     * list gives an empty result.
     */
    public List<SpriteSnapshot> snapshot(List<Sprite2D> sprites) {
        List<SpriteSnapshot> snapshots = new ArrayList<>();
        if (sprites == null) return snapshots;
        for (Sprite2D sprite : sprites) {
            if (sprite == null) continue;
            snapshots.add(new SpriteSnapshot(sprite, sprite.getImagePath(), sprite.isVisible()));
        }
        return snapshots;
    }

    /**
     * Gives each sprite its recorded image and visibility back. Other changes to the sprites, such as their
     * position, stay.
     */
    public void revert(List<SpriteSnapshot> snapshots) {
        if (snapshots == null) return;
        for (SpriteSnapshot snap : snapshots) {
            if (snap == null || snap.sprite() == null) continue;
            snap.sprite().setImagePath(snap.imagePath());
            snap.sprite().setVisible(snap.visible());
        }
    }
}
