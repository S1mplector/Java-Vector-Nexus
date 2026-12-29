package com.jvn.core.assets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Reads files in the background with threads that all of the program shares. The threads are named
 * {@code jvn-asset-io-}, have a slightly lower priority and don't keep the program running.
 *
 * <p>When the program ends, it waits up to 5 seconds for running tasks. The system property
 * {@code jvn.assetIoThreads} sets the number of threads.
 */
public final class AsyncAssetLoader {

  private static final Logger log = LoggerFactory.getLogger(AsyncAssetLoader.class);

  private static final String THREAD_COUNT_PROPERTY = "jvn.assetIoThreads";
  private static final int THREAD_COUNT = resolveThreadCount(
      Runtime.getRuntime().availableProcessors(),
      System.getProperty(THREAD_COUNT_PROPERTY));
  private static final ExecutorService EXECUTOR =
      Executors.newFixedThreadPool(THREAD_COUNT, namedThreadFactory("jvn-asset-io"));

  /**
   * Decides how many threads to use.
   *
   * @param availableProcessors number of processors
   * @param configuredValue number chosen by the user; may be {@code null}
   * @return the configured number, at most 16, or else twice the number of processors within 4 through 16
   */
  static int resolveThreadCount(int availableProcessors, String configuredValue) {
    int configured = parsePositiveInt(configuredValue);
    if (configured > 0) {
      return Math.min(16, configured);
    }
    int processors = Math.max(1, availableProcessors);
    return Math.max(4, Math.min(16, processors * 2));
  }

  /** Reads a positive number. Returns -1 for a missing or unusable one and logs a warning if it isn't a number. */
  private static int parsePositiveInt(String value) {
    if (value == null || value.isBlank()) return -1;
    try {
      int parsed = Integer.parseInt(value.trim());
      return parsed > 0 ? parsed : -1;
    } catch (NumberFormatException e) {
      log.warn("Ignoring invalid {} value '{}'", THREAD_COUNT_PROPERTY, value);
      return -1;
    }
  }

  /** Makes numbered background threads with a slightly lower priority. */
  private static ThreadFactory namedThreadFactory(String prefix) {
    AtomicInteger counter = new AtomicInteger(0);
    return r -> {
      Thread t = new Thread(r, prefix + "-" + counter.incrementAndGet());
      t.setDaemon(true);
      t.setPriority(Math.max(Thread.MIN_PRIORITY, Thread.NORM_PRIORITY - 1));
      return t;
    };
  }

  static {
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      log.debug("AsyncAssetLoader shutdown: waiting up to 5s for in-flight loads");
      EXECUTOR.shutdown();
      try {
        if (!EXECUTOR.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
          log.warn("AsyncAssetLoader: executor did not terminate cleanly within 5s");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }, "jvn-asset-io-shutdown"));
  }

  private AsyncAssetLoader() {}

  /**
   * Load the full contents of {@code url} as a byte array asynchronously.
   *
   * @param url the resource URL to read
   * @return a future that resolves to the raw bytes, or fails with {@link IOException}
   */
  public static CompletableFuture<byte[]> loadBytes(URL url) {
    if (url == null) return CompletableFuture.failedFuture(new IllegalArgumentException("url must not be null"));
    return CompletableFuture.supplyAsync(() -> {
      try (InputStream in = url.openStream()) {
        return in.readAllBytes();
      } catch (IOException e) {
        log.warn("AsyncAssetLoader: failed to read bytes from '{}': {}", url, e.getMessage());
        throw new java.util.concurrent.CompletionException(e);
      }
    }, EXECUTOR);
  }

  /**
   * Load the full contents of {@code url} as a string asynchronously.
   *
   * @param url     the resource URL to read
   * @param charset the charset to decode with
   * @return a future that resolves to the decoded string, or fails with {@link IOException}
   */
  public static CompletableFuture<String> loadText(URL url, Charset charset) {
    if (url == null) return CompletableFuture.failedFuture(new IllegalArgumentException("url must not be null"));
    if (charset == null) return CompletableFuture.failedFuture(new IllegalArgumentException("charset must not be null"));
    return loadBytes(url).thenApply(bytes -> new String(bytes, charset));
  }

  /** Returns the shared threads, for other work that shouldn't block the caller. Don't shut them down. */
  public static ExecutorService getExecutor() {
    return EXECUTOR;
  }

  /**
   * Lets running tasks finish and refuses new ones for the rest of the program's life. Calling it again does
   * nothing.
   */
  public static void shutdown() {
    EXECUTOR.shutdown();
  }

}
