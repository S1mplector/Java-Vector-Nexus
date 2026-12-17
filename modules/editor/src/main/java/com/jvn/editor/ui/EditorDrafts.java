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

/** One crash snapshot per open document and session, always outside the project. */
public final class EditorDrafts {
  private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "jvn-draft-writer");
    thread.setDaemon(true);
    return thread;
  });
  private static final Path DIRECTORY = Path.of(System.getProperty("user.home"), ".jvn-editor", "drafts");
  private final Path draft;
  private volatile String lastText;
  private volatile String failure;

  EditorDrafts(Path source) {
    this(DIRECTORY, source);
  }

  EditorDrafts(Path directory, Path source) {
    String key = source.toAbsolutePath().normalize().toString();
    UUID document = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    draft = directory.resolve(source.getFileName() + "-" + document.toString().substring(0, 8))
        .resolve(UUID.randomUUID().toString())
        .resolve(source.getFileName());
  }

  public static Path directory() { return DIRECTORY; }
  Path path() { return draft; }

  void snapshot(String text) {
    if (Objects.equals(lastText, text)) return;
    lastText = text;
    WRITER.execute(() -> {
      try {
        if (text == null) {
          Files.deleteIfExists(draft);
          Files.deleteIfExists(draft.getParent());
        } else {
          AtomicFiles.write(draft, text.getBytes(StandardCharsets.UTF_8));
        }
        failure = null;
      } catch (IOException error) {
        if (Objects.equals(lastText, text)) lastText = null;
        failure = error.getMessage();
      }
    });
  }

  String failure() { return failure; }
}
