package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paths of preview images inside and outside a project. */
class PuppeteerAssetFilesTest {
    @Test void pathsAreResolvedAndMadeRelativeAgain(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("art"));
        String body = Files.createFile(root.resolve("art/body.png")).toFile().getAbsolutePath();
        var files = new PuppeteerAssetFiles(root.toFile());
        assertEquals(body + " | missing.png", files.resolvePreviewAssetPathSpec("art/body.png || missing.png"));
        assertEquals("art/body.png | missing.png", files.relativizePreviewAssetPathSpec(body + "|missing.png"));
        assertNull(files.resolvePreviewAssetPathSpec(" "));
        assertEquals("", files.relativizePreviewAssetPathSpec(null));
    }

    @Test void withoutAnImageTheSizeIsUnknownAndTheWholeSpriteCounts() {
        var files = new PuppeteerAssetFiles(null);
        assertArrayEquals(new double[]{-1, -1}, files.resolveAssetNaturalSize("missing.png"));
        assertArrayEquals(new double[]{-50, 0, 50, 200},
            files.computeSnapshotVisualBounds(null, "missing.png", 0, 0, 100, 200, 0.5, 0));
    }
}
