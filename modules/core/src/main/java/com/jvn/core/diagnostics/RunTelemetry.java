package com.jvn.core.diagnostics;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * One sample of how a game started by the editor is running. The game prints about one per second as a line of
 * text, and the editor's run console picks these lines out of the output with {@link #isSample} and shows them.
 *
 * <p>There are two versions of the line. The newer one adds the heap limit and the number of garbage
 * collections, and is written only if one of them is known.
 *
 * @param scene class name of the scene on top, or {@code "None"}
 * @param fps frames per second since the last sample
 * @param renderMs average time to draw a frame, in milliseconds
 * @param heapBytes used heap memory
 * @param width width of the drawing area in pixels
 * @param height height of the drawing area in pixels
 * @param layerDraws images drawn for characters in a story, or -1 for other scenes
 * @param otherDraws other images drawn in a story, or -1 for other scenes
 * @param relights how often lit characters were computed again in a story, or -1 for other scenes
 * @param cpuPercent share of all processors that the game uses, 0 through 100, or -1 if unknown
 * @param caches the state of the image caches
 * @param heapLimitBytes most heap memory the game may use, or -1 if unknown
 * @param collectionCount garbage collections since the game was started, or -1 if unknown
 */
public record RunTelemetry(String scene, double fps, double renderMs, long heapBytes, int width,
                           int height, int layerDraws, int otherDraws, int relights, double cpuPercent, List<Cache> caches,
                           long heapLimitBytes, long collectionCount) {
  /** Creates a sample without a heap limit and garbage collection count, which become -1. */
  public RunTelemetry(String scene, double fps, double renderMs, long heapBytes, int width, int height,
                      int layerDraws, int otherDraws, int relights, double cpuPercent, List<Cache> caches) {
    this(scene, fps, renderMs, heapBytes, width, height, layerDraws, otherDraws, relights, cpuPercent, caches, -1, -1);
  }

  /** Start of a line that also has the heap limit and the number of garbage collections. */
  private static final String V2 = "[JVN-INSPECT/2]\t";
  /** Start of a line of the first version, which ends after the processor load and the caches. */
  public static final String PREFIX = "[JVN-INSPECT/1]\t";
  /**
   * Environment variable with the path of a folder through which the editor and the game it started exchange
   * files. Samples are sent only if it is set.
   */
  public static final String SESSION_ENV = "JVN_RUN_INSPECTOR";
  /**
   * Name of an empty file in that folder with which the editor asks the game to load its files again. The game
   * deletes it when it sees it.
   */
  public static final String RELOAD = "reload";

  /** Name of an empty file in that folder with which the editor asks for a list of what is in the image caches. */
  public static final String INVENTORY_REQUEST = "inspect-cache";
  /** Name of the file in that folder to which the game writes the list. */
  public static final String INVENTORY_REPORT = "cache-inventory.txt";
  /** Line that the game prints when the list has been written. */
  public static final String INVENTORY_READY = "[JVN-INSPECT] Cache inventory ready";

  /**
   * The state of one cache.
   *
   * @param name name to show
   * @param entries number of entries in the cache
   * @param bytes memory used
   * @param hits lookups that were found
   * @param misses lookups that were not found
   * @param recentResident the entry used last
   * @param lastMiss the last key that was not found
   */
  public record Cache(String name, int entries, long bytes, long hits, long misses,
                      String recentResident, String lastMiss) {}

  /** Writes the sample as one line of text. {@link #decode} reads it back. */
  public String encode() {
    var fields = new ArrayList<>(List.of(text(scene), Double.toString(fps), Double.toString(renderMs),
        Long.toString(heapBytes), Integer.toString(width), Integer.toString(height),
        Integer.toString(layerDraws), Integer.toString(otherDraws), Integer.toString(relights), Double.toString(cpuPercent)));
    boolean extended = heapLimitBytes >= 0 || collectionCount >= 0;
    if (extended) {
      fields.add(Long.toString(heapLimitBytes));
      fields.add(Long.toString(collectionCount));
    }
    for (Cache c : caches) fields.addAll(List.of(text(c.name), Integer.toString(c.entries),
        Long.toString(c.bytes), Long.toString(c.hits), Long.toString(c.misses),
        text(c.recentResident), text(c.lastMiss)));
    return (extended ? V2 : PREFIX) + String.join("\t", fields);
  }

  /** Returns whether a line of process output is a sample of any supported version. */
  public static boolean isSample(String line) {
    return line.startsWith(PREFIX) || line.startsWith(V2);
  }

  /**
   * Reads a line written by {@link #encode}. Values missing from the older version become -1.
   *
   * @throws IllegalArgumentException if the line isn't a complete sample or is too long
   */
  public static RunTelemetry decode(String line) {
    if (!isSample(line) || line.length() > 65536) throw new IllegalArgumentException("Invalid sample");
    boolean extended = line.startsWith(V2);
    int offset = extended ? 12 : 10;
    String[] f = line.substring(extended ? V2.length() : PREFIX.length()).split("\t", -1);
    if (f.length < offset || (f.length - offset) % 7 != 0) throw new IllegalArgumentException("Incomplete sample");
    List<Cache> caches = new ArrayList<>();
    for (int i = offset; i < f.length; i += 7) caches.add(new Cache(read(f[i]), Integer.parseInt(f[i+1]),
        Long.parseLong(f[i+2]), Long.parseLong(f[i+3]), Long.parseLong(f[i+4]), read(f[i+5]), read(f[i+6])));
    return new RunTelemetry(read(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]),
        Long.parseLong(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]), Integer.parseInt(f[6]),
        Integer.parseInt(f[7]), Integer.parseInt(f[8]), Double.parseDouble(f[9]), List.copyOf(caches),
        extended ? Long.parseLong(f[10]) : -1, extended ? Long.parseLong(f[11]) : -1);
  }

  /**
   * Encodes a text as Base64, so that tabs and line breaks in it can't break the line. Only the first 512
   * characters are kept.
   */
  private static String text(String s) {
    return Base64.getEncoder().encodeToString(s.substring(0, Math.min(s.length(), 512)).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Decodes a text written by {@link #text}.
   *
   * @throws IllegalArgumentException if it isn't valid Base64
   */
  private static String read(String s) {
    return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
  }
}
