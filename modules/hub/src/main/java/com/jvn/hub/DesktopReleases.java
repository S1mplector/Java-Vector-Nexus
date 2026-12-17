package com.jvn.hub;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Pattern;

/** Advisory only. Never execute downloaded code or follow links from the feed. */
final class DesktopReleases {
  private static final Pattern ENGINE = Pattern.compile("/releases/tag/engine-v([0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6})[\"'<]");
  private DesktopReleases() {}

  static String newerVersion(String repo, String installed) throws IOException, InterruptedException {
    HttpRequest request = HttpRequest.newBuilder(URI.create(repo + "/releases.atom"))
        .timeout(Duration.ofSeconds(8)).header("Accept", "application/atom+xml").build();
    try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build()) {
      var response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) throw new IOException("Release feed unavailable");
      return select(response.body(), installed);
    }
  }

  static String select(String feed, String installed) {
    if (!installed.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) return null;
    long current = numeric(installed);
    String result = null;
    var matches = ENGINE.matcher(feed);
    while (matches.find()) {
      String candidate = matches.group(1);
      long version = numeric(candidate);
      if (version > current) {
        current = version;
        result = candidate;
      }
    }
    return result;
  }

  private static long numeric(String version) {
    String[] parts = version.split("\\.");
    return Long.parseLong(parts[0]) * 1_000_000_000_000L
        + Long.parseLong(parts[1]) * 1_000_000L + Long.parseLong(parts[2]);
  }
}
