package com.jvn.fx.image;

import com.jvn.core.assets.ImageEffects;
import com.jvn.plugin.api.image.*;
import javafx.scene.image.*;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.LoggerFactory;

/**
 * Computes image effects in the background and keeps the finished frames.
 *
 * <p>An effect such as an animated distortion is too slow to compute while drawing. The first request for an
 * image therefore starts the work on a separate thread, and later requests get the frames once they are ready.
 * All methods are called on the JavaFX thread; only the computing of pixels happens elsewhere.
 *
 * <p>An entry belongs to an image object and an effect object, not to a path: the same picture loaded twice is
 * computed twice. What was used least recently is dropped when the frames together take more than 96 MiB or
 * there are more than 24 entries. Close the cache to end its thread.
 */
public final class FxImageEffectCache implements AutoCloseable {
  /** Memory that all finished frames together may take. */
  private static final long BUDGET = 96L * 1024 * 1024;
  private static final int MAX_EDGE = 1080;
  private static final int MAX_PENDING = 4;
  /** What a result depends on. The image and the effect are compared by identity, the parameters by value. */
  private record Key(Image source, ImageEffect effect, Map<String, Double> parameters) {
    @Override public boolean equals(Object other) {
      return other instanceof Key key && source == key.source && effect == key.effect && parameters.equals(key.parameters);
    }
    @Override public int hashCode() { return 31 * (31 * System.identityHashCode(source) + System.identityHashCode(effect)) + parameters.hashCode(); }
  }
  /** One request: first the pending work, then either the finished frames or a message about the failure. */
  private static final class Entry {
    Future<Drawings> pending;
    List<Image> frames;
    double fps;
    long bytes;
    String status = "Preparing drawings…";
  }
  /** The worker converts straight ARGB to JavaFX's premultiplied format before it hands off the buffers. */
  private record Drawings(int width, int height, double fps, List<IntBuffer> buffers) {
    static Drawings convert(ImageAnimation animation) throws InterruptedException {
      var first = animation.frames().getFirst();
      var format = PixelFormat.getIntArgbPreInstance();
      List<IntBuffer> buffers = new ArrayList<>();
      for (ImagePixels frame : animation.frames()) {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        int[] argb = frame.pixels();
        IntBuffer buffer = IntBuffer.wrap(argb);
        for (int i = 0; i < argb.length; i++) {
          if ((argb[i] >>> 24) != 255) format.setArgb(buffer, i, 0, argb.length, argb[i]);
        }
        buffers.add(buffer);
      }
      return new Drawings(first.width(), first.height(), animation.framesPerSecond(), buffers);
    }
  }

  private final Map<Key, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);
  private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
      new ArrayBlockingQueue<>(MAX_PENDING), task -> {
    Thread thread = new Thread(task, "jvn-image-effect"); thread.setDaemon(true); return thread;
  });
  private ImageEffect lastEffect;
  private Map<String, Double> lastSupplied, lastResolved;
  private long bytes;
  private boolean closed;
  private String status = "Choose an image";
  /**
   * Returns a text for the user about the last call of {@link #frame}: the progress, the size of the finished
   * animation or an error.
   */
  public String status() { return status; }

  /**
   * Returns an image with an effect applied. The work is done in the background: until it is finished, and if
   * it fails, the original image is returned. {@link #status()} tells why.
   *
   * @param source the image
   * @param effectId effect to apply; blank for none
   * @param supplied settings of the effect by name
   * @param timeMs time in milliseconds, which selects the frame of an animated effect
   */
  public Image frame(Image source, String effectId, Map<String, Double> supplied, long timeMs) {
    if (closed || source == null || effectId == null || effectId.isBlank()) return source;
    var registry = ImageEffects.registry();
    ImageEffect effect = registry == null ? null : registry.find(effectId).orElse(null);
    if (effect == null) { status = "Effect unavailable: " + effectId; return source; }
    Map<String, Double> parameters;
    try {
      if (effect == lastEffect && supplied.equals(lastSupplied)) parameters = lastResolved;
      else {
        parameters = effect.resolve(supplied);
        lastEffect = effect; lastSupplied = Map.copyOf(supplied); lastResolved = parameters;
      }
    }
    catch (RuntimeException error) { status = "Invalid settings: " + error.getMessage(); return source; }
    Key key = new Key(source, effect, parameters);
    Entry entry = entries.get(key);
    if (entry == null || entry.pending != null) {
      // A skipped expression may never be drawn again. Reclaim its slot even on a different request.
      for (Entry candidate : entries.values()) {
        if (candidate.pending != null && candidate.pending.isDone()) finish(candidate);
      }
      trim(key);
    }
    if (entry == null) {
      if (source.getPixelReader() == null) { status = "Loading image…"; return source; }
      if (entries.values().stream().filter(e -> e.pending != null).count() >= MAX_PENDING) {
        status = "Preparing drawings…"; return source;
      }
      var snapshot = snapshot(source);
      entry = new Entry();
      worker.purge();
      entry.pending = worker.submit(() -> {
        ImagePixels pixels = snapshot.call();
        ImageAnimation result = effect.prepare(pixels, parameters);
        if (result.frames().getFirst().width() != pixels.width() || result.frames().getFirst().height() != pixels.height())
          throw new IllegalArgumentException("Image effects must preserve dimensions");
        return Drawings.convert(result);
      });
      entries.put(key, entry);
      trim(key);
    }
    status = entry.status;
    if (entry.frames == null) return source;
    int frame = (int) ((Math.max(0L, timeMs) / 1000.0 * entry.fps) % entry.frames.size());
    return entry.frames.get(frame);
  }
  /** Publish completed drawings without copying their pixels again on the application thread. */
  private void finish(Entry entry) {
    try {
      Drawings result = entry.pending.get();
      List<Image> frames = new ArrayList<>();
      for (IntBuffer buffer : result.buffers()) {
        frames.add(new WritableImage(new PixelBuffer<>(result.width(), result.height(), buffer,
            PixelFormat.getIntArgbPreInstance())));
      }
      entry.frames = List.copyOf(frames);
      entry.fps = result.fps();
      entry.status = frames.size() + " drawings · " + (int) entry.fps + " fps";
      entry.bytes = (long) result.width() * result.height() * Integer.BYTES * frames.size();
      bytes += entry.bytes;
    } catch (Exception error) {
      if (error instanceof InterruptedException) Thread.currentThread().interrupt();
      Throwable cause = error.getCause() == null ? error : error.getCause();
      entry.status = "Effect failed: " + cause.getMessage();
      LoggerFactory.getLogger(FxImageEffectCache.class).warn("Image effect failed", cause);
    } finally {
      entry.pending = null;
    }
  }

  /**
   * Drops the least recently used entries until the cache is within its limits, and cancels their work if it
   * isn't finished.
   *
   * @param keep the entry that was just requested, which stays in any case
   */
  private void trim(Key keep) {
    var it = entries.entrySet().iterator();
    while ((bytes > BUDGET || entries.size() > 24) && it.hasNext()) {
      var oldest = it.next();
      if (oldest.getKey().equals(keep)) continue;
      Entry value = oldest.getValue();
      if (value.pending != null) value.pending.cancel(true);
      bytes -= value.bytes; it.remove();
    }
  }
  /**
   * Copy native rows while the source is safe to read. Do the sampling and alpha conversion on the worker.
   * For exceptionally wide images keep the original bounded sampler instead of allocating full-width rows.
   */
  private static Callable<ImagePixels> snapshot(Image source) {
    int sw = (int) source.getWidth(), sh = (int) source.getHeight();
    PixelReader reader = source.getPixelReader();
    if (sw > 2 * MAX_EDGE || reader.getPixelFormat().getType() != PixelFormat.Type.BYTE_BGRA_PRE) {
      ImagePixels pixels = copyPixels(source);
      return () -> pixels;
    }
    double scale = Math.min(1, (double) MAX_EDGE / Math.max(sw, sh));
    int w = Math.max(1, (int) Math.round(sw * scale)), h = Math.max(1, (int) Math.round(sh * scale));
    int stride = sw * 4;
    var format = PixelFormat.getByteBgraPreInstance();
    byte[] rows = new byte[stride * h];
    for (int y = 0; y < h; y++) {
      reader.getPixels(0, Math.min(sh - 1, (int) (y / scale)), sw, 1, format, rows, y * stride, stride);
    }
    return () -> {
      ByteBuffer buffer = ByteBuffer.wrap(rows);
      int[] pixels = new int[w * h];
      for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        pixels[y * w + x] = format.getArgb(buffer, Math.min(sw - 1, (int) (x / scale)), y, stride);
      }
      return new ImagePixels(w, h, pixels);
    };
  }

  /**
   * Copies an image's pixels, reduced to at most 1080 pixels on the longer side by taking the nearest ones. The
   * cache does this before it hands the work to its thread, which then only has numbers to deal with.
   */
  public static ImagePixels copyPixels(Image source) {
    int sw = (int) source.getWidth(), sh = (int) source.getHeight();
    double scale = Math.min(1, (double) MAX_EDGE / Math.max(sw, sh));
    int w = Math.max(1, (int) Math.round(sw * scale)), h = Math.max(1, (int) Math.round(sh * scale));
    int[] pixels = new int[w * h]; PixelReader reader = source.getPixelReader();
    if (w == sw && h == sh) {
      reader.getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
    } else {
      for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
        pixels[y * w + x] = reader.getArgb(Math.min(sw - 1, (int) (x / scale)), Math.min(sh - 1, (int) (y / scale)));
    }
    return new ImagePixels(w, h, pixels);
  }
  /** Drops all prepared images and cancels work that is still running. */
  public void clear() {
    entries.values().forEach(entry -> { if (entry.pending != null) entry.pending.cancel(true); });
    entries.clear(); bytes = 0; worker.purge(); lastEffect = null; lastSupplied = null; lastResolved = null;
  }
  @Override public void close() { closed = true; clear(); worker.shutdownNow(); }
}
