package com.jvn.core.assets;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the files of a game from a web server and keeps them in memory. Those that weren't used for the longest
 * time are forgotten first.
 *
 * <p>A web server can't list its folders, so {@link #list} is always empty. Every lookup blocks until the file
 * is loaded, with a limit of 10 seconds for connecting and 30 for each wait for data. Not safe for use by
 * several threads.
 */
public class HttpAssetManager implements AssetManager {
  private static final Logger log = LoggerFactory.getLogger(HttpAssetManager.class);

  private final String baseUrl;
  /**
   * Size in bytes above which the cache forgets files. One file at most is forgotten for each one that is
   * added, so the cache can be larger for a while.
   */
  private final long maxCacheBytes;
  /**
   * The loaded files by path, the one that wasn't used for the longest time first. It keeps track of its total
   * size.
   */
  private final Map<String, byte[]> cache = new LinkedHashMap<String, byte[]>(16, 0.75f, true) {
    private long totalBytes = 0;

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
      if (totalBytes > maxCacheBytes) {
        totalBytes -= eldest.getValue().length;
        return true;
      }
      return false;
    }

    @Override
    public byte[] put(String key, byte[] value) {
      byte[] prev = super.put(key, value);
      if (prev != null) {
        totalBytes -= prev.length;
      }
      totalBytes += value.length;
      return prev;
    }
  };

  /**
   * Creates a manager.
   *
   * @param baseUrl address in front of all paths, with or without a slash at the end
   * @param maxCacheBytes size of the cache in bytes
   */
  public HttpAssetManager(String baseUrl, long maxCacheBytes) {
    this.baseUrl = ensureTrailingSlash(baseUrl);
    this.maxCacheBytes = maxCacheBytes;
  }

  /**
   * Creates a manager with a cache of 64 MB.
   *
   * @param baseUrl address in front of all paths, with or without a slash at the end
   */
  public HttpAssetManager(String baseUrl) {
    this(baseUrl, 64 * 1024 * 1024);
  }

  /** Returns whether a file can be loaded. For this, it is downloaded and cached unless it already is. */
  @Override
  public boolean exists(AssetType type, String name) {
    try {
      return fetch(type, name) != null;
    } catch (IOException e) {
      return false;
    }
  }

  /**
   * Returns the address of a file, without checking that it exists. {@code null} only if the address isn't
   * valid.
   */
  @Override
  public URL url(AssetType type, String name) {
    try {
      String path = AssetPaths.build(type, name);
      String fullUrl = baseUrl + path;
      return new URI(fullUrl).toURL();
    } catch (URISyntaxException | java.net.MalformedURLException e) {
      log.warn("Invalid URL for asset {}/{}: {}", type, name, e.getMessage());
      return null;
    }
  }

  @Override
  public InputStream open(AssetType type, String name) throws IOException {
    byte[] data = fetch(type, name);
    if (data == null) {
      throw new IOException("Asset not found: " + name);
    }
    return new ByteArrayInputStream(data);
  }

  /** Always returns an empty list and logs a warning. */
  @Override
  public List<String> list(String directory) {
    // HTTP asset manager cannot list directories (no directory index available)
    log.warn("HttpAssetManager does not support directory listing");
    return Collections.emptyList();
  }

  /**
   * Returns the contents of a file from the cache or the server.
   *
   * @throws IOException if it can't be loaded, which is also logged
   */
  private byte[] fetch(AssetType type, String name) throws IOException {
    String path = AssetPaths.build(type, name);
    String cacheKey = path;

    // Check cache first
    byte[] cached = cache.get(cacheKey);
    if (cached != null) {
      return cached;
    }

    // Fetch from remote
    String fullUrl = baseUrl + path;
    try {
      log.debug("Fetching asset from HTTP: {}", fullUrl);
      URLConnection conn = new URI(fullUrl).toURL().openConnection();
      conn.setConnectTimeout(10_000);
      conn.setReadTimeout(30_000);

      try (InputStream is = conn.getInputStream()) {
        byte[] data = is.readAllBytes();
        cache.put(cacheKey, data);
        return data;
      }
    } catch (IOException | URISyntaxException e) {
      log.warn("Failed to fetch asset from {}: {}", fullUrl, e.getMessage());
      throw new IOException("Failed to fetch asset: " + name, e);
    }
  }

  /** Makes an address end with a slash. A missing address becomes empty. */
  private String ensureTrailingSlash(String url) {
    if (url == null || url.isEmpty()) return "";
    return url.endsWith("/") ? url : url + "/";
  }
}
