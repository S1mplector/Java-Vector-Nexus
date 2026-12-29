package com.jvn.editor.ui.actioneditor;

import com.jvn.core.diagnostics.WarnOnce;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The animation clips saved in a project, as {@code .clip} files under {@code config/puppeteer/clips} and its
 * subfolders.
 *
 * <p>Nothing is kept in memory: {@link #list} reads all files each time, so it always shows what is on disk but
 * shouldn't be called for every frame. Reading and writing happens on the calling thread.
 */
final class AnimationClipLibrary {
    private static final String EXTENSION = ".clip";

    /**
     * A saved clip.
     *
     * @param relativePath path within the library, with forward slashes and the {@code .clip} ending
     * @param clip the contents of the file
     */
    record Entry(String relativePath, AnimationClip clip) {
        /**
         * Returns the name written in the file, which can differ from the file's own name if it was copied or
         * renamed.
         */
        String displayName() {
            return clip.getName();
        }

        /** Returns the folder within the library, or an empty text for a clip that isn't in a subfolder. */
        String folder() {
            return relativePath.substring(0, Math.max(0, relativePath.lastIndexOf('/')));
        }
    }

    private final @Nullable Path root;

    private AnimationClipLibrary(@Nullable Path root) {
        this.root = root;
    }

    /**
     * Returns the library of a project. Without a project, the library is empty and can't save clips. The
     * folder isn't created until a clip is saved.
     */
    static AnimationClipLibrary of(@Nullable File projectRoot) {
        return new AnimationClipLibrary(projectRoot == null
            ? null
            : projectRoot.toPath().resolve("config").resolve("puppeteer").resolve("clips").normalize());
    }

    /** Returns whether there is a project to save clips in. */
    boolean canSave() {
        return root != null;
    }

    /** Returns whether at least one clip can be read. This reads the whole library. */
    boolean hasClips() {
        return !list().isEmpty();
    }

    /**
     * Returns all clips that can be read, sorted by path without regard to case. A file that can't be read is
     * left out and logged once. If the folder can't be searched, the list is empty.
     */
    List<Entry> list() {
        if (root == null || !Files.isDirectory(root)) return List.of();
        List<Entry> entries = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.filter(AnimationClipLibrary::isClip).toList()) {
                try {
                    entries.add(new Entry(
                        root.relativize(path).toString().replace('\\', '/'), AnimationClip.loadFrom(path)));
                } catch (Exception e) {
                    WarnOnce.warn("The animation clip " + path + " could not be read, so it is not listed: " + e);
                }
            }
        } catch (IOException | UncheckedIOException e) {
            WarnOnce.warn("The animation clips in " + root + " could not be listed: " + e);
            return List.of();
        }
        entries.sort((left, right) -> left.relativePath().compareToIgnoreCase(right.relativePath()));
        return entries;
    }

    /** Returns whether a path is a file with the ending {@code .clip}. */
    private static boolean isClip(Path path) {
        return Files.isRegularFile(path) && path.getFileName().toString().endsWith(EXTENSION);
    }

    /**
     * Saves a clip and names it after its file. An existing file with the same path is replaced.
     *
     * @param clip clip to save; its name is changed
     * @param path where to save it inside the library, such as {@code motion/hero_enter}; the ending may be
     *     left out
     * @return the name of the file with its ending, or null when the path is empty, not valid, or outside the
     *     library, or when there is no project
     * @throws IOException if the file can't be written
     */
    @Nullable String save(AnimationClip clip, String path) throws IOException {
        Path file = resolve(path);
        if (file == null) return null;
        String fileName = file.getFileName().toString();
        clip.setName(withoutExtension(fileName));
        clip.saveTo(file);
        return fileName;
    }

    /**
     * Turns a path typed by the user into a file of the library. Backslashes and slashes at either end are
     * accepted. A path such as {@code ../x} that leads out of the library gives null.
     */
    private @Nullable Path resolve(String path) {
        if (root == null) return null;
        String name = path.trim().replace('\\', '/').replaceAll("^/+|/+$", "");
        name = withoutExtension(name).trim();
        if (name.isEmpty()) return null;
        try {
            Path file = root.resolve(name + EXTENSION).normalize();
            return file.startsWith(root) ? file : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** Returns a name without the {@code .clip} ending, or unchanged if it has another one or none. */
    private static String withoutExtension(String name) {
        return name.endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
    }
}
