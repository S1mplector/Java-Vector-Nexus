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
  /** Whether the program runs on Windows, where a file that is open in another program can't be replaced. */
  private static final boolean WINDOWS =
      System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
  /** How often a replacement is tried in total. The waits between the attempts add up to 155 ms. */
  private static final int BUSY_ATTEMPTS = 6;
  /** Held while a file is replaced, because Windows refuses replacements at the same time. */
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
    write(destination, contents, null);
  }

  /**
   * Stages a complete file and checks the expected contents immediately before each replacement attempt.
   * A null expectation is unconditional. The lock coordinates JVN writers only. Other processes can
   * still modify the destination between the final check and the move.
   *
   * @throws IOException if an expected file disappeared or changed, or the write failed
   */
  public static void write(Path destination, byte[] contents, byte[] expected) throws IOException {
    Path target = destination.toAbsolutePath().normalize();
    Files.createDirectories(target.getParent());
    Path temporary = Files.createTempFile(target.getParent(), "." + target.getFileName() + "-", ".tmp");
    try {
      Files.write(temporary, contents);
      replaceWhenFree(temporary, target, expected);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  /**
   * Replaces the target and tries again if another program seems to have it open. It waits 5 ms after the first
   * attempt and twice as long after each further one. The lock isn't held while waiting.
   *
   * @throws IOException the failure of the last attempt, or of any attempt if it has another cause or the
   *     thread is interrupted while waiting
   */
  private static void replaceWhenFree(Path temporary, Path target, byte[] expected) throws IOException {
    long waitMs = 5;
    for (int attempt = 1; ; attempt++) {
      try {
        // Windows also refuses simultaneous replacements, so this process does them one at a time.
        synchronized (REPLACE_LOCK) {
          if (expected != null && (Files.isSymbolicLink(target)
              || !java.util.Arrays.equals(expected, Files.readAllBytes(target)))) {
            throw new IOException("The file changed while saving. Review the latest version and try again.");
          }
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

  /**
   * Returns whether a failure can mean that another program has the target open. This is only possible on
   * Windows. The exception doesn't say so clearly, so a missing permission is taken for it too.
   */
  private static boolean mayBeBusy(FileSystemException e, Path target) {
    // A sharing violation has no exception type of its own.
    return WINDOWS && !Files.isDirectory(target)
        && (e instanceof AccessDeniedException || e.getClass() == FileSystemException.class);
  }

  /**
   * Moves the finished file over the target in one step or, if the file system can't do that, with an ordinary
   * replacement.
   */
  private static void replace(Path temporary, Path target) throws IOException {
    try {
      Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException ex) {
      Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
