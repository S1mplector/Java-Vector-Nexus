package com.jvn.core.tween;

import java.util.ArrayList;
import java.util.List;

/** Updates running tweens and removes those that have finished. Not thread-safe. */
public class TweenRunner {
  private final List<TweenTask> tasks = new ArrayList<>();
  /** Tweens added during update() are deferred to the next frame to avoid CME. */
  private final List<TweenTask> pendingAdds = new ArrayList<>();
  private boolean updating = false;

  /** Adds a task. If it is added during an update, it runs from the next one. {@code null} is ignored. */
  public void add(TweenTask task) {
    if (task == null) return;
    if (updating) pendingAdds.add(task);
    else tasks.add(task);
  }

  /** Returns the number of tasks, without those added during the current update. */
  public int activeCount() { return tasks.size(); }

  /**
   * Updates all tasks. A task that throws is removed, the others are still updated, and the first exception
   * is thrown at the end.
   *
   * @param deltaMs time passed in milliseconds; negative values count as 0
   * @throws IllegalStateException if called from within a task
   */
  public void update(long deltaMs) {
    if (updating) {
      throw new IllegalStateException("TweenRunner.update cannot be called recursively");
    }
    long safeDeltaMs = Math.max(0L, deltaMs);
    RuntimeException firstFailure = null;
    int writeIdx = 0;
    updating = true;
    try {
      for (int readIdx = 0; readIdx < tasks.size(); readIdx++) {
        TweenTask t = tasks.get(readIdx);
        boolean keep = false;
        try {
          t.update(safeDeltaMs);
          keep = !t.isFinished();
        } catch (RuntimeException ex) {
          // Remove a poisoned task, but finish compacting the runner so one
          // callback cannot corrupt every tween scheduled after it.
          if (firstFailure == null) firstFailure = ex;
        }
        if (keep) {
          if (writeIdx != readIdx) tasks.set(writeIdx, t);
          writeIdx++;
        }
      }
    } finally {
      // Always restore a valid compact list and publish deferred additions,
      // including when a task throws.
      while (tasks.size() > writeIdx) tasks.remove(tasks.size() - 1);
      updating = false;
      if (!pendingAdds.isEmpty()) {
        tasks.addAll(pendingAdds);
        pendingAdds.clear();
      }
    }
    if (firstFailure != null) throw firstFailure;
  }

  /** Something that changes over time until it is finished. */
  public static abstract class TweenTask {
    /**
     * Moves the task on.
     *
     * @param deltaMs time passed in milliseconds, never negative
     */
    public abstract void update(long deltaMs);
    /** Returns whether the task can be removed. Checked after each update. */
    public abstract boolean isFinished();
  }
}
