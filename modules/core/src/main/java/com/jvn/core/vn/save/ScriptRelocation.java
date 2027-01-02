package com.jvn.core.vn.save;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Translates step indexes of one version of a script into indexes of another, so that a save still continues at the same
 * line after the game was updated.
 *
 * <p>The steps that both versions have in common are found as a file comparison would find them:
 * <ol>
 * <li>Steps that appear only once in both versions, which most lines do, are matched if they are in the same order.</li>
 * <li>Between them, the longest common sequence is matched. This tells repeated lines such as {@code ...} apart by what
 * surrounds them.</li>
 * <li>Lines and choices that are left and appear only once in both versions have been moved, and are followed.</li>
 * </ol>
 *
 * <p>Steps that don't match were edited or removed. If a passage between two matches still has the same number of steps,
 * each step is taken for the edited version of the one in the same place. This also lets a save be loaded with a
 * translated script. If the number has changed, the passage counts as rewritten, and {@link #place} gives its beginning:
 * reading a few lines again is better than missing some.
 *
 * <p>The comparison is done once, when the relocation is created. Its time grows slightly faster than the length of the
 * scripts; passages that are too long and too repetitive to compare are treated as rewritten. Relocations don't change
 * and can be used by any thread.
 */
final class ScriptRelocation {
  /** Keeps all indexes, for saves that don't say what their script looked like and for scripts that haven't changed. */
  static final ScriptRelocation NONE = new ScriptRelocation(new int[0], new boolean[0], 0);

  /** Longest sequences are only searched if the product of both lengths is at most this, which takes 4 MB. */
  private static final int MAX_COMPARISONS = 1_000_000;
  private static final int UNMATCHED = -1;

  /** Where each old step would continue in the new script. */
  private final int[] places;
  /** Whether the step at that place is the same one, perhaps edited. */
  private final boolean[] same;
  private final int newSize;

  private ScriptRelocation(int[] places, boolean[] same, int newSize) {
    this.places = places;
    this.same = same;
    this.newSize = newSize;
  }

  /**
   * Compares two versions of a script.
   *
   * @param before the script that the indexes belong to, or {@code null} if it isn't known
   * @param after the script in which the steps are searched
   * @return the relocation; {@link #NONE} if {@code before} is {@code null} or both are equal
   */
  static ScriptRelocation between(@Nullable ScriptOutline before, ScriptOutline after) {
    if (before == null || before.equals(after)) return NONE;
    int[] matches = new int[before.size()];
    Arrays.fill(matches, UNMATCHED);
    matchInOrder(before, after, matches);
    matchMoved(before, after, matches);

    int[] places = new int[matches.length];
    boolean[] same = new boolean[matches.length];
    int start = 0;
    while (start < matches.length) {
      if (matches[start] != UNMATCHED) {
        places[start] = matches[start];
        same[start] = true;
        start++;
        continue;
      }
      int end = start;
      while (end < matches.length && matches[end] == UNMATCHED) end++;
      int newStart = start == 0 ? 0 : matches[start - 1] + 1;
      int newEnd = end == matches.length ? after.size() : matches[end];
      boolean sameLength = newEnd - newStart == end - start;
      for (int i = start; i < end; i++) {
        places[i] = sameLength ? newStart + i - start : newStart;
        same[i] = sameLength && ScriptOutline.sameType(before.step(i), after.step(places[i]));
      }
      start = end;
    }
    return new ScriptRelocation(places, same, after.size());
  }

  /** Returns whether all indexes stay as they are. */
  boolean isNone() {
    return this == NONE;
  }

  /**
   * Returns where the story continues instead of at an old index.
   *
   * @param index index in the old script; one past its last step means its end
   * @return the same step, the one that replaced it, or the one that now follows the last step before it. This can be one
   *     past the last step. An index that the old script doesn't have is returned unchanged.
   */
  int place(int index) {
    if (isNone() || index < 0 || index > places.length) return index;
    return index == places.length ? newSize : places[index];
  }

  /**
   * Returns where a call continues after it returns. This is right after the call itself, so that steps that were added
   * there run as well. If the call is gone, it is the place of the old index.
   *
   * @param returnIndex old index of the step after the call
   */
  int placeReturn(int returnIndex) {
    int call = returnIndex - 1;
    return !isNone() && call >= 0 && call < places.length && same[call] ? places[call] + 1 : place(returnIndex);
  }

  /**
   * Translates a set of steps, such as the lines a player has read. Steps that were removed or belong to a rewritten
   * passage are left out, as new text must not count as read.
   *
   * @return a new set, or the given one if nothing has changed
   */
  Set<Integer> findAll(Set<Integer> indexes) {
    if (isNone()) return indexes;
    Set<Integer> found = new HashSet<>();
    for (Integer index : indexes) {
      if (index != null && index >= 0 && index < places.length && same[index]) found.add(places[index]);
    }
    return found;
  }

  /** A part of both scripts that is still to be compared. The ends are exclusive. */
  private record Range(int oldStart, int oldEnd, int newStart, int newEnd) {}

  /** Matches steps that come in the same order in both scripts. */
  private static void matchInOrder(ScriptOutline before, ScriptOutline after, int[] matches) {
    // A list of its own instead of recursion, whose depth would depend on the script.
    Deque<Range> open = new ArrayDeque<>();
    open.push(new Range(0, before.size(), 0, after.size()));
    while (!open.isEmpty()) {
      Range range = matchEnds(before, after, open.pop(), matches);
      if (range.oldStart == range.oldEnd || range.newStart == range.newEnd) continue;
      List<int[]> anchors = longestIncreasing(uniquePairs(before, after, range));
      if (anchors.isEmpty()) {
        matchLongestSequence(before, after, range, matches);
        continue;
      }
      int oldStart = range.oldStart;
      int newStart = range.newStart;
      for (int[] anchor : anchors) {
        matches[anchor[0]] = anchor[1];
        open.push(new Range(oldStart, anchor[0], newStart, anchor[1]));
        oldStart = anchor[0] + 1;
        newStart = anchor[1] + 1;
      }
      open.push(new Range(oldStart, range.oldEnd, newStart, range.newEnd));
    }
  }

  /** Matches equal steps at the beginning and the end of a range and returns what is left between them. */
  private static Range matchEnds(ScriptOutline before, ScriptOutline after, Range range, int[] matches) {
    int oldStart = range.oldStart;
    int oldEnd = range.oldEnd;
    int newStart = range.newStart;
    int newEnd = range.newEnd;
    while (oldStart < oldEnd && newStart < newEnd && before.step(oldStart) == after.step(newStart)) {
      matches[oldStart++] = newStart++;
    }
    while (oldStart < oldEnd && newStart < newEnd && before.step(oldEnd - 1) == after.step(newEnd - 1)) {
      matches[--oldEnd] = --newEnd;
    }
    return new Range(oldStart, oldEnd, newStart, newEnd);
  }

  /** Returns the old and new index of steps that appear exactly once in both parts of a range, by old index. */
  private static List<int[]> uniquePairs(ScriptOutline before, ScriptOutline after, Range range) {
    Map<Integer, Integer> oldSteps = uniqueSteps(before, range.oldStart, range.oldEnd);
    Map<Integer, Integer> newSteps = uniqueSteps(after, range.newStart, range.newEnd);
    List<int[]> pairs = new ArrayList<>();
    for (int i = range.oldStart; i < range.oldEnd; i++) {
      int step = before.step(i);
      int newIndex = newSteps.getOrDefault(step, UNMATCHED);
      if (newIndex != UNMATCHED && oldSteps.getOrDefault(step, UNMATCHED) != UNMATCHED) {
        pairs.add(new int[] {i, newIndex});
      }
    }
    return pairs;
  }

  /** Returns the index of each step in a part of a script, or {@link #UNMATCHED} for those that appear repeatedly. */
  private static Map<Integer, Integer> uniqueSteps(ScriptOutline script, int start, int end) {
    Map<Integer, Integer> steps = new HashMap<>();
    for (int i = start; i < end; i++) steps.merge(script.step(i), i, (first, second) -> UNMATCHED);
    return steps;
  }

  /** Returns as many of the pairs as possible whose new indexes increase as well, by patience sorting. */
  private static List<int[]> longestIncreasing(List<int[]> pairs) {
    int[] previous = new int[pairs.size()];
    // For each length, the pair that ends the sequence of this length with the lowest new index.
    int[] ends = new int[pairs.size()];
    int length = 0;
    for (int i = 0; i < pairs.size(); i++) {
      int low = 0;
      int high = length;
      while (low < high) {
        int middle = (low + high) >>> 1;
        if (pairs.get(ends[middle])[1] < pairs.get(i)[1]) low = middle + 1;
        else high = middle;
      }
      previous[i] = low == 0 ? -1 : ends[low - 1];
      ends[low] = i;
      if (low == length) length++;
    }
    List<int[]> longest = new ArrayList<>(length);
    for (int i = length == 0 ? -1 : ends[length - 1]; i >= 0; i = previous[i]) longest.add(pairs.get(i));
    Collections.reverse(longest);
    return longest;
  }

  /** Matches the longest common sequence of a range, unless that would take too long. */
  private static void matchLongestSequence(ScriptOutline before, ScriptOutline after, Range range, int[] matches) {
    int oldLength = range.oldEnd - range.oldStart;
    int newLength = range.newEnd - range.newStart;
    if ((long) oldLength * newLength > MAX_COMPARISONS) return;
    // Length of the longest sequence in what follows each pair of steps.
    int[][] lengths = new int[oldLength + 1][newLength + 1];
    for (int i = oldLength - 1; i >= 0; i--) {
      for (int j = newLength - 1; j >= 0; j--) {
        lengths[i][j] = before.step(range.oldStart + i) == after.step(range.newStart + j)
            ? lengths[i + 1][j + 1] + 1
            : Math.max(lengths[i + 1][j], lengths[i][j + 1]);
      }
    }
    int i = 0;
    int j = 0;
    while (i < oldLength && j < newLength) {
      if (before.step(range.oldStart + i) == after.step(range.newStart + j)) {
        matches[range.oldStart + i++] = range.newStart + j++;
      } else if (lengths[i + 1][j] >= lengths[i][j + 1]) {
        i++;
      } else {
        j++;
      }
    }
  }

  /**
   * Matches the lines and choices that are left and appear only once in both scripts. Commands aren't followed, because a
   * removed command and a new one elsewhere can easily be equal by chance.
   */
  private static void matchMoved(ScriptOutline before, ScriptOutline after, int[] matches) {
    for (int[] pair : uniquePairs(before, after, new Range(0, before.size(), 0, after.size()))) {
      if (matches[pair[0]] == UNMATCHED && ScriptOutline.isInteractive(before.step(pair[0]))) matches[pair[0]] = pair[1];
    }
  }
}
