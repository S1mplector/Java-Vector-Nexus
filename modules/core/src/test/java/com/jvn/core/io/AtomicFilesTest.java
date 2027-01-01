package com.jvn.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class AtomicFilesTest {
  @TempDir Path directory;

  @Test
  void concurrentWritersNeverShareTemporaryFiles() throws Exception {
    Path destination = directory.resolve("save.json");
    CountDownLatch start = new CountDownLatch(1);
    var futures = new ArrayList<Future<?>>();
    try (var pool = Executors.newFixedThreadPool(8)) {
      for (int i = 0; i < 24; i++) {
        String text = Integer.toString(i).repeat(20000);
        futures.add(pool.submit(() -> {
          start.await();
          AtomicFiles.write(destination, text.getBytes(StandardCharsets.UTF_8));
          return null;
        }));
      }
      start.countDown();
      for (Future<?> future : futures) future.get(10, TimeUnit.SECONDS);
    }
    String actual = Files.readString(destination);
    assertTrue(java.util.stream.IntStream.range(0, 24)
        .anyMatch(i -> actual.equals(Integer.toString(i).repeat(20000))));
    try (var files = Files.list(directory)) { assertEquals(1, files.count()); }
  }

  @Test
  void onlyOneOfTwoWritersCanReplaceTheSameBaseline() throws Exception {
    Path destination = Files.writeString(directory.resolve("chapter.vns"), "base");
    byte[] expected = Files.readAllBytes(destination);
    var start = new CountDownLatch(1);
    var results = new ArrayList<Future<Boolean>>();
    try (var pool = Executors.newFixedThreadPool(2)) {
      for (String text : java.util.List.of("one", "two")) {
        results.add(pool.submit(() -> {
          start.await();
          try {
            AtomicFiles.write(destination, text.getBytes(StandardCharsets.UTF_8), expected);
            return true;
          } catch (IOException stale) {
            return false;
          }
        }));
      }
      start.countDown();
      assertNotEquals(results.get(0).get(10, TimeUnit.SECONDS), results.get(1).get(10, TimeUnit.SECONDS));
    }
    assertTrue(java.util.List.of("one", "two").contains(Files.readString(destination)));
    try (var files = Files.list(directory)) { assertEquals(1, files.count()); }
  }

  @Test
  void replacementWaitsForAnotherProgramToReleaseTheFile() throws Exception {
    Path destination = Files.writeString(directory.resolve("save.json"), "old");
    var held = new java.io.RandomAccessFile(destination.toFile(), "r");
    Thread release = new Thread(() -> {
      try {
        Thread.sleep(40);
        held.close();
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
    });
    release.start();
    try {
      AtomicFiles.write(destination, "new".getBytes(StandardCharsets.UTF_8));
    } finally {
      release.join();
    }
    assertEquals("new", Files.readString(destination));
  }

  @Test
  void failedReplacementPreservesDestinationAndCleansTemporaryFile() throws Exception {
    Path destination = Files.createDirectory(directory.resolve("save.json"));
    Path existing = Files.writeString(destination.resolve("keep.txt"), "keep");
    assertThrows(IOException.class, () -> AtomicFiles.write(destination, new byte[] {1, 2}));
    assertEquals("keep", Files.readString(existing));
    try (var files = Files.list(directory)) { assertEquals(1, files.count()); }
  }
}
