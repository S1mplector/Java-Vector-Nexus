package com.jvn.core.io;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/** Replaces a file only after its complete contents have been written beside it. */
public final class AtomicFiles {
  private static final boolean WINDOWS =
      System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
  private static final int BUSY_ATTEMPTS = 6;
  private static final Object REPLACE_LOCK = new Object();

  private AtomicFiles() {}

  /**
   * Uses a unique sibling temporary file so independent writers cannot truncate
   * or delete each other's work. The last completed replacement wins. Falls back
   * to a regular replacement when the filesystem does not support atomic moves.
   * On Windows, a destination that another program briefly holds open is retried
   * for a fraction of a second before the write fails.
   */
  public static void write(Path destination, byte[] contents) throws IOException {
    Path target = destination.toAbsolutePath().normalize();
    Files.createDirectories(target.getParent());
    Path temporary = Files.createTempFile(target.getParent(), "." + target.getFileName() + "-", ".tmp");
    try {
      Files.write(temporary, contents);
      replaceWhenFree(temporary, target);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  private static void replaceWhenFree(Path temporary, Path target) throws IOException {
    long waitMs = 5;
    for (int attempt = 1; ; attempt++) {
      try {
        // Windows also refuses simultaneous replacements, so this process does them one at a time.
        synchronized (REPLACE_LOCK) {
          replace(temporary, target);
        }
        return;
      } catch (FileSystemException e) {
        if (attempt == BUSY_ATTEMPTS || !mayBeBusy(e, target)) throw e;
        try {
          Thread.sleep(waitMs);
        } catch (InterruptedException interrupted) {
          Thread.currentThread().interrupt();
          throw e;
        }
        waitMs *= 2;
      }
    }
  }

  private static boolean mayBeBusy(FileSystemException e, Path target) {
    // A sharing violation has no exception type of its own.
    return WINDOWS && !Files.isDirectory(target)
        && (e instanceof AccessDeniedException || e.getClass() == FileSystemException.class);
  }

  private static void replace(Path temporary, Path target) throws IOException {
    try {
      Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException ex) {
      Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
