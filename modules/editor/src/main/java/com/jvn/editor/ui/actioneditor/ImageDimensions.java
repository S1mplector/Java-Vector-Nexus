package com.jvn.editor.ui.actioneditor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import javax.imageio.ImageIO;

/**
 * Finds the sizes of image files without decoding them, which makes opening a scene with many large images
 * fast. Sizes are kept for the 1024 files used last; a file that has changed is read again.
 *
 * <p>It can be used from several threads, but they wait for each other.
 */
public final class ImageDimensions {
    /**
     * Width and height of an image in pixels. The components are named like getters so that the record can
     * stand in for an image.
     */
    public record Size(double getWidth, double getHeight) {}
    /**
     * A remembered size with the length and time of the file it belongs to. If either has changed, the size is
     * outdated.
     */
    private record Entry(long size, java.nio.file.attribute.FileTime modified, Size dimensions) {}
    private final LinkedHashMap<Path, Entry> cache = new LinkedHashMap<>(64, 0.75f, true);

    /**
     * Returns the size of an image file. Formats that Java's own readers don't know are loaded completely with
     * JavaFX.
     *
     * @param file path of the file
     * @return the size; 0 by 0 if the file isn't a readable image
     * @throws IOException if the file doesn't exist or can't be read
     */
    public synchronized Size read(String file) throws IOException {
        Path path = Path.of(file).toAbsolutePath().normalize();
        var attributes = Files.readAttributes(path, BasicFileAttributes.class);
        Entry cached = cache.get(path);
        if (cached != null && cached.size == attributes.size()
                && cached.modified.equals(attributes.lastModifiedTime())) return cached.dimensions;
        Size dimensions = null;
        try (var input = ImageIO.createImageInputStream(path.toFile())) {
            if (input != null) {
                var readers = ImageIO.getImageReaders(input);
                if (readers.hasNext()) {
                    var reader = readers.next();
                    try {
                        reader.setInput(input, true, true);
                        dimensions = new Size(reader.getWidth(0), reader.getHeight(0));
                    } finally { reader.dispose(); }
                }
            }
        }
        if (dimensions == null) {
            // Preserve JavaFX-supported formats without an installed ImageIO reader.
            var image = new javafx.scene.image.Image(path.toUri().toString(), false);
            dimensions = new Size(image.getWidth(), image.getHeight());
        }
        cache.put(path, new Entry(attributes.size(), attributes.lastModifiedTime(), dimensions));
        if (cache.size() > 1024) cache.remove(cache.keySet().iterator().next());
        return dimensions;
    }
}
