package com.jvn.fx.vn;

import com.jvn.core.assets.BoundedImageCache;
import com.jvn.fx.vn.VnStageLightingSupport.Raster;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import javafx.scene.image.Image;
import org.slf4j.LoggerFactory;

/**
 * Runs stage lighting in the background and holds the last completed lighting for a draw slot while its current
 * pose is rendered.
 *
 * <p>A slot stands for one picture in the scene, such as a layer of a character, whose light changes over time.
 * A slot has at most one job at a time, and few jobs run overall. While a character moves, some positions are
 * therefore skipped instead of piling up work.
 *
 * <p>Only the calculation runs on other threads. All methods must be called on the JavaFX thread, and results
 * are put into the caches there by {@link #collect()}.
 */
final class VnStageRenderJobs implements AutoCloseable {
  private static final int MAX_PENDING = 4;

  private final ThreadPoolExecutor workers = new ThreadPoolExecutor(2, 2, 2, TimeUnit.SECONDS,
      new ArrayBlockingQueue<>(MAX_PENDING), task -> {
        Thread thread = new Thread(task, "jvn-stage-lighting");
        thread.setDaemon(true);
        return thread;
      });
  /** Running and waiting jobs by slot. */
  private final Map<String, Job> pending = new LinkedHashMap<>();
  private long frame;
  /** Last finished picture of each slot, with the most recently used ones at the end. */
  private final LinkedHashMap<String, Completed> completed = new LinkedHashMap<>(16, 0.75f, true);

  /** Creates the threads, which end by themselves after two seconds without work. */
  VnStageRenderJobs() { workers.allowCoreThreadTimeOut(true); }

  /**
   * Starts a new frame and puts finished pictures into their caches. If lighting failed, the unlit picture is
   * used and the error logged, so that it isn't tried again on every frame.
   */
  void collect() {
    frame++;
    Iterator<Map.Entry<String, Job>> jobs = pending.entrySet().iterator();
    while (jobs.hasNext()) {
      var entry = jobs.next();
      Job job = entry.getValue();
      if (!job.result().isDone()) continue;
      jobs.remove();
      try {
        Raster raster = job.result().get();
        job.cache().put(job.key(), raster == null ? job.source() : raster.image());
        completed.put(entry.getKey(), new Completed(job.key(), frame));
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        return;
      } catch (ExecutionException ex) {
        job.cache().put(job.key(), job.source());
        LoggerFactory.getLogger(VnStageRenderJobs.class).warn("Stage lighting render failed", ex.getCause());
      }
    }
    while (completed.size() > 64) completed.pollFirstEntry();
  }

  /**
   * Returns whether a job for a slot can be started now. After a job has finished, a slot waits for two frames,
   * so that a moving character doesn't keep the processor busy all the time.
   */
  boolean canSubmit(String slot) {
    Completed last = completed.get(slot);
    return !workers.isShutdown() && pending.size() < MAX_PENDING && !pending.containsKey(slot)
        && (last == null || frame - last.frame() >= 2);
  }

  /**
   * Starts a job. Check {@link #canSubmit} first.
   *
   * @param slot picture in the scene that is being lit
   * @param key key under which the result is put into the cache
   * @param source the unlit picture, used if lighting fails or changes nothing
   * @param cache receives the result
   * @param shade calculates the lit picture; runs on another thread and may return {@code null} for no change
   */
  void submit(String slot, String key, Image source, BoundedImageCache<Image> cache, Supplier<Raster> shade) {
    pending.put(slot, new Job(key, source, cache, workers.submit(shade::get)));
  }

  /**
   * Returns the last finished picture of a slot, which may be for an earlier position.
   *
   * @return the picture, or {@code null} if there is none or it is no longer in the cache
   */
  Image previous(String slot, BoundedImageCache<Image> cache) {
    Completed last = completed.get(slot);
    return last == null ? null : cache.get(last.key());
  }

  /** Cancels all jobs and forgets the finished ones. The caches are not changed. */
  void clear() {
    pending.values().forEach(job -> job.result().cancel(true));
    pending.clear();
    completed.clear();
    workers.purge();
  }

  /** Cancels all jobs and stops the threads. No more jobs can be started. */
  @Override public void close() {
    clear();
    workers.shutdownNow();
  }

  /** Which picture was finished last, and in which frame. */
  private record Completed(String key, long frame) {}

  /** A running job with what is needed to store its result. */
  private record Job(String key, Image source, BoundedImageCache<Image> cache, Future<Raster> result) {}
}
