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

/** The animation clips saved in a project, under {@code config/puppeteer/clips}. */
final class AnimationClipLibrary {
    private static final String EXTENSION = ".clip";

    /** A saved clip. The path is relative to the library and uses forward slashes. */
    record Entry(String relativePath, AnimationClip clip) {
        String displayName() {
            return clip.getName();
        }

        String folder() {
            return relativePath.substring(0, Math.max(0, relativePath.lastIndexOf('/')));
        }
    }

    private final @Nullable Path root;

    private AnimationClipLibrary(@Nullable Path root) {
        this.root = root;
    }

    /** The library of a project. Without a project, the library is empty and cannot save clips. */
    static AnimationClipLibrary of(@Nullable File projectRoot) {
        return new AnimationClipLibrary(projectRoot == null
            ? null
            : projectRoot.toPath().resolve("config").resolve("puppeteer").resolve("clips").normalize());
    }

    boolean canSave() {
        return root != null;
    }

    boolean hasClips() {
        return !list().isEmpty();
    }

    /** All clips that can be read, sorted by path. */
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

    private static boolean isClip(Path path) {
        return Files.isRegularFile(path) && path.getFileName().toString().endsWith(EXTENSION);
    }

    /**
     * Saves a clip and names it after its file.
     *
     * @param path where to save it inside the library, such as {@code motion/hero_enter}
     * @return the name of the file, or null when the path is empty, not valid, or outside the library
     */
    @Nullable String save(AnimationClip clip, String path) throws IOException {
        Path file = resolve(path);
        if (file == null) return null;
        String fileName = file.getFileName().toString();
        clip.setName(withoutExtension(fileName));
        clip.saveTo(file);
        return fileName;
    }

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

    private static String withoutExtension(String name) {
        return name.endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
    }
}
