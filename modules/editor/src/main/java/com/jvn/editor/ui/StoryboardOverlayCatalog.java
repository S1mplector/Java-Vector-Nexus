package com.jvn.editor.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Finds the storyboard images of a project, for showing them over the preview. Storyboards can be anywhere, so
 * without a chosen folder their place is guessed from the names of folders.
 *
 * <p>The search reads the project's folders and belongs on a background thread. Folders that can't be read are
 * treated as empty.
 */
final class StoryboardOverlayCatalog {
  /** How many folders deep images are searched below a storyboard folder. */
  private static final int MAX_SCAN_DEPTH = 10;
  /** How many folders deep the project is searched for storyboard folders. */
  private static final int DISCOVERY_DEPTH = 4;
  /** Folder names, in lower case, that mean storyboards. */
  private static final List<String> STORYBOARD_TOKENS =
      List.of("storyboard", "storyboards", "animatic", "boards", "board", "shots", "shot");
  /** Places to look at first, relative to the project. */
  private static final List<String> COMMON_ROOTS =
      List.of(
          "storyboard",
          "storyboards",
          "game/storyboard",
          "game/storyboards",
          "boards",
          "board",
          "animatic",
          "reference/storyboards",
          "references/storyboards",
          "reference/storyboard",
          "references/storyboard",
          "docs/storyboards",
          "docs/storyboard",
          "assets/storyboards",
          "assets/storyboard");

  private StoryboardOverlayCatalog() {
  }

  /**
   * Looks for images in a chosen folder or, if that is blank, in folders that look like storyboards. If those
   * have no images, every image of the project is listed, with the likeliest ones first.
   *
   * @param projectRoot project folder; may be {@code null}
   * @param folderOverride chosen folder, absolute or relative to the project, possibly in quotes
   * @return the images with texts for the user. A chosen folder that doesn't exist gives no images instead of a
   *     guess.
   */
  static ScanResult scan(Path projectRoot, String folderOverride) {
    if (projectRoot == null || !Files.isDirectory(projectRoot)) {
      return new ScanResult("No project loaded", "Open a project to browse storyboard frames.", List.of());
    }
    Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
    String override = cleanPathValue(folderOverride);
    if (!override.isBlank()) {
      Path explicit = resolveOverride(normalizedRoot, override);
      if (explicit == null || !Files.isDirectory(explicit)) {
        return new ScanResult(
            "Manual folder",
            "Storyboard folder not found: " + override,
            List.of());
      }
      List<Path> frames = collectImages(List.of(explicit));
      String label = "Manual folder: " + displayPath(normalizedRoot, explicit);
      String status = frames.isEmpty()
          ? "No storyboard frames found in " + displayPath(normalizedRoot, explicit) + "."
          : "Loaded " + frames.size() + " storyboard frame" + (frames.size() == 1 ? "" : "s") + ".";
      return new ScanResult(label, status, frames);
    }

    List<Path> preferredRoots = discoverStoryboardRoots(normalizedRoot);
    List<Path> preferredFrames = collectImages(preferredRoots);
    if (!preferredFrames.isEmpty()) {
      String label;
      if (preferredRoots.size() == 1) {
        label = "Auto: " + displayPath(normalizedRoot, preferredRoots.get(0));
      } else {
        label = "Auto-detected storyboard folders";
      }
      String status =
          "Loaded " + preferredFrames.size() + " storyboard frame"
              + (preferredFrames.size() == 1 ? "" : "s")
              + ".";
      return new ScanResult(label, status, preferredFrames);
    }

    List<Path> fallback = collectImages(List.of(normalizedRoot));
    fallback.sort(Comparator
        .comparingInt(StoryboardOverlayCatalog::rankPath)
        .reversed()
        .thenComparing(path -> displayPath(normalizedRoot, path), String.CASE_INSENSITIVE_ORDER));
    if (fallback.isEmpty()) {
      return new ScanResult("Project images", "No image files found in the current project.", List.of());
    }
    return new ScanResult(
        "Project images",
        "No storyboard folder found. Showing project images instead.",
        fallback);
  }

  /**
   * Returns a path relative to the project if it is inside it, and otherwise the full path. It always uses
   * {@code /}.
   */
  static String displayPath(Path projectRoot, Path path) {
    if (path == null) return "";
    Path normalized = path.toAbsolutePath().normalize();
    if (projectRoot != null) {
      Path normalizedRoot = projectRoot.toAbsolutePath().normalize();
      if (normalized.startsWith(normalizedRoot)) {
        return normalizedRoot.relativize(normalized).toString().replace('\\', '/');
      }
    }
    return normalized.toString().replace('\\', '/');
  }

  /** Returns the chosen folder as an absolute path, or {@code null} if the text isn't a valid path. */
  private static Path resolveOverride(Path projectRoot, String folderOverride) {
    if (folderOverride == null || folderOverride.isBlank()) return null;
    try {
      Path path = Path.of(cleanPathValue(folderOverride));
      if (!path.isAbsolute()) {
        path = projectRoot.resolve(path).normalize();
      }
      return path.toAbsolutePath().normalize();
    } catch (Exception ignored) {
            // reason: non-critical operation; exception swallowed to prevent crash propagation
      return null;
    }
  }

  /**
   * Returns the folders that look like storyboards: first the usual places that exist, then all others whose
   * name or parent folder fits, with the best match and the shallowest first. Folders may contain each other.
   */
  private static List<Path> discoverStoryboardRoots(Path projectRoot) {
    Set<Path> candidates = new LinkedHashSet<>();
    for (String commonRoot : COMMON_ROOTS) {
      Path candidate = projectRoot.resolve(commonRoot).normalize();
      if (Files.isDirectory(candidate)) candidates.add(candidate);
    }
    try (Stream<Path> stream = Files.walk(projectRoot, DISCOVERY_DEPTH)) {
      stream
          .filter(Files::isDirectory)
          .map(Path::toAbsolutePath)
          .map(Path::normalize)
          .filter(path -> !Objects.equals(path, projectRoot))
          .filter(StoryboardOverlayCatalog::looksLikeStoryboardDirectory)
          .sorted(Comparator
              .comparingInt(StoryboardOverlayCatalog::rankPath)
              .reversed()
              .thenComparingInt(StoryboardOverlayCatalog::depth)
              .thenComparing(Path::toString, String.CASE_INSENSITIVE_ORDER))
          .forEach(candidates::add);
    } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
    }
    return new ArrayList<>(candidates);
  }

  /** Returns all images below the folders without duplicates, sorted by path within each folder. */
  private static List<Path> collectImages(List<Path> roots) {
    LinkedHashSet<Path> images = new LinkedHashSet<>();
    for (Path root : roots) {
      if (root == null || !Files.isDirectory(root)) continue;
      try (Stream<Path> stream = Files.walk(root, MAX_SCAN_DEPTH)) {
        stream
            .filter(Files::isRegularFile)
            .map(Path::toAbsolutePath)
            .map(Path::normalize)
            .filter(StoryboardOverlayCatalog::isImageFile)
            .sorted(Comparator.comparing(Path::toString, String.CASE_INSENSITIVE_ORDER))
            .forEach(images::add);
      } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
      }
    }
    return new ArrayList<>(images);
  }

  /**
   * Returns whether the folder or one of its parents has a name from {@link #STORYBOARD_TOKENS}. Because the
   * full path counts, this is true for every folder if the project itself is in such a folder.
   */
  private static boolean looksLikeStoryboardDirectory(Path path) {
    if (path == null) return false;
    String normalized = normalizePath(path);
    for (String token : STORYBOARD_TOKENS) {
      if (normalized.contains("/" + token + "/") || normalized.endsWith("/" + token)) {
        return true;
      }
    }
    return false;
  }

  /** Returns whether the file is an image, by its extension. */
  private static boolean isImageFile(Path path) {
    if (path == null) return false;
    String name = path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".png")
        || name.endsWith(".jpg")
        || name.endsWith(".jpeg")
        || name.endsWith(".webp")
        || name.endsWith(".bmp")
        || name.endsWith(".gif");
  }

  /**
   * Rates how much a path looks like a storyboard. Several words can add up, so {@code storyboards} counts more
   * than {@code board}. Higher is better; 0 means that nothing speaks for it.
   */
  private static int rankPath(Path path) {
    String normalized = normalizePath(path);
    int score = 0;
    if (normalized.contains("storyboards")) score += 600;
    if (normalized.contains("storyboard")) score += 500;
    if (normalized.contains("animatic")) score += 350;
    if (normalized.contains("/boards/")) score += 260;
    if (normalized.endsWith("/boards")) score += 240;
    if (normalized.contains("/board/")) score += 200;
    if (normalized.endsWith("/board")) score += 180;
    if (normalized.contains("shot")) score += 90;
    if (normalized.contains("reference")) score += 45;
    if (normalized.contains("/ref/")) score += 20;
    return score;
  }

  /** Returns a path in the form used for comparing: absolute, in lower case and with forward slashes. */
  private static String normalizePath(Path path) {
    return path == null
        ? ""
        : path.toAbsolutePath().normalize().toString().replace('\\', '/').toLowerCase(Locale.ROOT);
  }

  /** Returns how many parts an absolute path has, to list folders near the top first. */
  private static int depth(Path path) {
    return path == null ? Integer.MAX_VALUE : path.toAbsolutePath().normalize().getNameCount();
  }

  /**
   * Removes one pair of quotes around a path, as Windows adds them when a path is copied. Without quotes, the
   * text is returned as it is, including spaces at its ends, because file names may contain them.
   *
   * @param raw typed or pasted path; may be {@code null}
   */
  static String cleanPathValue(String raw) {
    if (raw == null || raw.isBlank()) return "";
    int start = firstNonWhitespace(raw);
    int end = lastNonWhitespace(raw);
    if (start < 0 || end < start) return "";
    char first = raw.charAt(start);
    char last = raw.charAt(end);
    boolean doubleQuoted = first == '"' && last == '"';
    boolean singleQuoted = first == '\'' && last == '\'';
    if (doubleQuoted || singleQuoted) {
      return raw.substring(start + 1, end);
    }
    return raw;
  }

  /** Returns the position of the first character that isn't a space, or -1. */
  private static int firstNonWhitespace(String value) {
    for (int i = 0; i < value.length(); i++) {
      if (!Character.isWhitespace(value.charAt(i))) return i;
    }
    return -1;
  }

  /** Returns the position of the last character that isn't a space, or -1. */
  private static int lastNonWhitespace(String value) {
    for (int i = value.length() - 1; i >= 0; i--) {
      if (!Character.isWhitespace(value.charAt(i))) return i;
    }
    return -1;
  }

  /**
   * Result of a search.
   *
   * @param sourceLabel where the images come from, for the user
   * @param statusMessage how the search went, for the user
   * @param frames absolute paths of the images
   */
  record ScanResult(String sourceLabel, String statusMessage, List<Path> frames) {
  }
}
