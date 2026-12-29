package com.jvn.hub;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Finds out whether a newer engine release was published. The Hub only tells the user about it. Nothing is
 * downloaded or run, and links in the feed are not followed, so a manipulated feed can at most show a wrong
 * version number.
 */
final class DesktopReleases {
  /**
   * Matches the address of an engine release in the feed. Other release tags are ignored. The length of the
   * numbers is limited so that {@link #numeric} can't overflow.
   */
  private static final Pattern ENGINE = Pattern.compile("/releases/tag/engine-v([0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6})[\"'<]");
  private DesktopReleases() {}

  /**
   * Asks the repository's release feed for a version above the installed one. It waits for the network, up to
   * about 12 seconds, so don't call it on the Swing thread.
   *
   * @param repo address of the repository without a slash at the end
   * @param installed version of this installation
   * @return the newest version, or {@code null} if there is none or the installed one isn't in the form
   *     {@code 1.2.3}
   * @throws IOException if the feed can't be loaded
   */
  static String newerVersion(String repo, String installed) throws IOException, InterruptedException {
    HttpRequest request = HttpRequest.newBuilder(URI.create(repo + "/releases.atom"))
        .timeout(Duration.ofSeconds(8)).header("Accept", "application/atom+xml").build();
    try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build()) {
      var response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) throw new IOException("Release feed unavailable");
      return select(response.body(), installed);
    }
  }

  /**
   * Returns the highest engine version in a feed that is above the installed one, or {@code null}. The order of
   * the releases in the feed doesn't matter.
   */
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

  /**
   * Turns {@code major.minor.patch} into one number, so that versions can be compared by it. Each part has room
   * for six digits.
   */
  private static long numeric(String version) {
    String[] parts = version.split("\\.");
    return Long.parseLong(parts[0]) * 1_000_000_000_000L
        + Long.parseLong(parts[1]) * 1_000_000L + Long.parseLong(parts[2]);
  }
}
