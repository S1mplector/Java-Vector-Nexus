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
  private static final Pattern ENGINE = Pattern.compile("/releases/tag/engine-v([0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8})[\"'<]");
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
    if (!installed.matches("[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}")) return null;
    var current = Runtime.Version.parse(canonical(installed));
    String result = null;
    var matches = ENGINE.matcher(feed);
    while (matches.find()) {
      String candidate = matches.group(1);
      var version = Runtime.Version.parse(canonical(candidate));
      if (version.compareTo(current) > 0) {
        current = version;
        result = candidate;
      }
    }
    return result;
  }

  private static String canonical(String version) {
    String[] parts = version.split("\\.");
    // Java versions disallow a leading or trailing zero component.
    return "1." + Integer.parseInt(parts[0]) + "." + Integer.parseInt(parts[1]) + "."
        + Integer.parseInt(parts[2]) + ".1";
  }
}
