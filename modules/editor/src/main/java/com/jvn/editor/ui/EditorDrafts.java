package com.jvn.editor.ui;

import com.jvn.core.io.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Keeps a copy of a document's unsaved text, so that the work isn't lost if the editor ends unexpectedly. The
 * copies are in the user's home folder and never in the project. Each editor tab has its own object, and with
 * it a new folder, so several sessions with the same file don't overwrite each other.
 *
 * <p>Files are written on one background thread that all documents share.
 */
public final class EditorDrafts {
  /** Writes all drafts, one after another. The thread doesn't keep the program running. */
  private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "jvn-draft-writer");
    thread.setDaemon(true);
    return thread;
  });
  private static final Path DIRECTORY = Path.of(System.getProperty("user.home"), ".jvn-editor", "drafts");
  /** File of this document and session. */
  private final Path draft;
  /** Text that was last passed on for writing, or {@code null} if there is no draft or writing failed. */
  private volatile String lastText;
  /** Message of the last failure, or {@code null}. */
  private volatile String failure;

  /** Creates the drafts of a document in the user's home folder. Nothing is written yet. */
  EditorDrafts(Path source) {
    this(DIRECTORY, source);
  }

  /**
   * Creates the drafts of a document in another folder, for tests.
   *
   * @param directory folder for all drafts
   * @param source the document. The folder of its draft is named after its folder and a short value made from
   *     its whole path.
   */
  EditorDrafts(Path directory, Path source) {
    String key = source.toAbsolutePath().normalize().toString();
    UUID document = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    Path parent = source.toAbsolutePath().normalize().getParent();
    String group = parent == null ? "files" : String.valueOf(parent.getFileName());
    draft = directory.resolve(group + "-" + document.toString().substring(0, 8))
        .resolve(UUID.randomUUID().toString())
        .resolve(source.getFileName());
  }

  /** Keeps a separate recovery copy before a confirmed replacement or reload, even on immediate exit. */
  void preserve(String text) throws IOException {
    AtomicFiles.write(draft, text.getBytes(StandardCharsets.UTF_8));
  }

  /** Returns the folder for all drafts, which may not exist. */
  public static Path directory() { return DIRECTORY; }
  Path path() { return draft; }

  /**
   * A draft that can be opened again.
   *
   * @param file the draft
   * @param modified time of the last change in milliseconds since 1970
   */
  public record Copy(Path file, long modified) {
    /** Returns the name, folder and local time of the draft for a list. */
    @Override public String toString() {
      return file.getFileName() + "  ·  " + file.getParent().getParent().getFileName()
          + "  ·  " + java.time.Instant.ofEpochMilli(modified)
              .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().withNano(0);
    }
  }

  /**
   * Returns the drafts of all documents and sessions, latest first. This reads the disk on the calling thread.
   *
   * @throws IOException if the folder can't be read
   */
  public static java.util.List<Copy> available() throws IOException {
    if (!Files.isDirectory(DIRECTORY)) return java.util.List.of();
    try (var files = Files.walk(DIRECTORY, 3)) {
      return files.filter(path -> DIRECTORY.relativize(path).getNameCount() == 3)
          .filter(path -> Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
          .filter(path -> !path.getFileName().toString().endsWith(".tmp"))
          .map(path -> new Copy(path, path.toFile().lastModified()))
          .sorted(java.util.Comparator.comparingLong(Copy::modified).reversed())
          .toList();
    }
  }

  /**
   * Writes the text to the draft in the background. Nothing happens if the text is the same as last time.
   *
   * @param text the unsaved text, or {@code null} to delete the draft because everything is saved
   */
  void snapshot(String text) {
    if (Objects.equals(lastText, text)) return;
    lastText = text;
    WRITER.execute(() -> {
      try {
        if (text == null) {
          Files.deleteIfExists(draft);
          Files.deleteIfExists(draft.getParent());
        } else {
          preserve(text);
        }
        failure = null;
      } catch (IOException error) {
        if (Objects.equals(lastText, text)) lastText = null;
        failure = error.getMessage();
      }
    });
  }

  /**
   * Returns why the last draft couldn't be written, or {@code null}. As it is written in the background, a
   * failure shows up only some time after {@link #snapshot}.
   */
  String failure() { return failure; }
}
