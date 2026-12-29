package com.jvn.hub;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Starts the Hub from its self-contained jar.
 *
 * <p>The Hub needs an engine checkout so that it can run Gradle, open the documentation and start the editor.
 * The jar therefore contains one as a zip file, which this class unpacks to
 * {@code ~/.jvn/engine-hub/<version>/<checksum>/engine}. It then starts {@link JvnHub} with that folder as
 * {@code --project-root}. A second zip file with a Gradle cache is optional; it lets Gradle work without
 * downloading.
 *
 * <p>Another version of the jar gets another folder, so a new Hub never overwrites the workspace of an old one.
 * The system property {@code jvn.packagedEngineRoot} or the environment variable
 * {@code JVN_PACKAGED_ENGINE_ROOT} replaces {@code ~/.jvn/engine-hub}.
 */
public final class PackagedHubLauncher {
  /** The engine checkout in the jar. */
  private static final String BUNDLE_RESOURCE = "/com/jvn/hub/packaged-engine.zip";
  /** The Gradle cache in the jar, which can be missing. */
  private static final String GRADLE_CACHE_RESOURCE = "/com/jvn/hub/packaged-gradle-cache.zip";
  /** System property for the folder that holds the unpacked engines. */
  private static final String INSTALL_ROOT_PROPERTY = "jvn.packagedEngineRoot";
  /** Environment variable for the same folder, which is used if the property isn't set. */
  private static final String INSTALL_ROOT_ENV = "JVN_PACKAGED_ENGINE_ROOT";
  /** File that is written last, so its presence means that the engine was unpacked completely. */
  private static final String MARKER_FILE = ".jvn-packaged-engine.properties";
  /** File that is written last to the unpacked Gradle cache. */
  private static final String GRADLE_CACHE_MARKER_FILE = ".jvn-packaged-gradle-cache.properties";

  private PackagedHubLauncher() {
  }

  /**
   * Unpacks the engine if needed and starts the Hub. With {@code --project-root} or the system property
   * {@code jvn.projectRoot}, nothing is unpacked and the Hub starts with that folder instead. With
   * {@code --extract-only}, the engine is unpacked, its folder is printed and the Hub doesn't start.
   *
   * <p>Any error is printed and ends the process with exit code 1.
   */
  public static void main(String[] args) {
    try {
      Path explicitRoot = explicitProjectRoot(args);
      if (explicitRoot != null) {
        launchHub(args, explicitRoot);
        return;
      }

      Bundle bundle = copyBundleToTempFile();
      Path projectRoot = ensureExtractedWorkspace(bundle);
      Bundle gradleCache = copyOptionalBundleToTempFile(
          GRADLE_CACHE_RESOURCE,
          "jvn-packaged-gradle-cache-");
      if (gradleCache != null) {
        ensureExtractedGradleCache(projectRoot, gradleCache);
      }
      if (hasFlag(args, "--extract-only")) {
        System.out.println(projectRoot.toAbsolutePath().normalize());
        return;
      }
      List<String> delegatedArgs = new ArrayList<>(List.of(args));
      delegatedArgs.removeIf("--extract-only"::equals);
      delegatedArgs.add("--project-root");
      delegatedArgs.add(projectRoot.toString());
      launchHub(delegatedArgs.toArray(String[]::new), projectRoot);
    } catch (Exception e) {
      System.err.println("JVN packaged hub failed to start: " + e.getMessage());
      e.printStackTrace(System.err);
      System.exit(1);
    }
  }

  /**
   * Starts the Hub in this process, telling it that it doesn't run from source code.
   *
   * @param projectRoot engine folder that the Hub works with
   */
  private static void launchHub(String[] args, Path projectRoot) {
    System.setProperty("jvn.projectRoot", projectRoot.toAbsolutePath().normalize().toString());
    System.setProperty("jvn.runningFromSource", "false");
    JvnHub.main(args);
  }

  /**
   * Returns the engine folder that the user chose, or {@code null} to use the one from the jar. The argument
   * {@code --project-root} comes before the system property {@code jvn.projectRoot}. The folder isn't checked.
   */
  private static Path explicitProjectRoot(String[] args) {
    for (int i = 0; args != null && i < args.length - 1; i++) {
      if ("--project-root".equals(args[i])) {
        return Paths.get(args[i + 1]).toAbsolutePath().normalize();
      }
    }
    String prop = System.getProperty("jvn.projectRoot");
    if (prop != null && !prop.isBlank()) {
      return Paths.get(prop).toAbsolutePath().normalize();
    }
    return null;
  }

  /** Returns whether an argument is given. */
  private static boolean hasFlag(String[] args, String flag) {
    if (args == null || flag == null) return false;
    for (String arg : args) {
      if (flag.equals(arg)) return true;
    }
    return false;
  }

  /**
   * Copies the engine from the jar to a temporary file.
   *
   * @throws IOException if the jar doesn't contain it, for example because it was built as a normal jar
   */
  private static Bundle copyBundleToTempFile() throws IOException, NoSuchAlgorithmException {
    Bundle bundle = copyOptionalBundleToTempFile(BUNDLE_RESOURCE, "jvn-packaged-engine-");
    if (bundle == null) {
      throw new IOException("missing bundled engine workspace resource: " + BUNDLE_RESOURCE);
    }
    return bundle;
  }

  /**
   * Copies a zip file from the jar to a temporary file and calculates its checksum on the way. The file is
   * deleted when the process ends.
   *
   * @param prefix start of the name of the temporary file
   * @return the copy, or {@code null} if the jar doesn't contain the file
   */
  private static Bundle copyOptionalBundleToTempFile(String resource, String prefix)
      throws IOException, NoSuchAlgorithmException {
    MessageDigest digest = MessageDigest.getInstance("SHA-256");
    Path temp = Files.createTempFile(prefix, ".zip");
    temp.toFile().deleteOnExit();
    try (InputStream raw = PackagedHubLauncher.class.getResourceAsStream(resource)) {
      if (raw == null) {
        Files.deleteIfExists(temp);
        return null;
      }
      try (DigestInputStream in = new DigestInputStream(new BufferedInputStream(raw), digest)) {
        Files.copy(in, temp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      }
    }
    return new Bundle(temp, HexFormat.of().formatHex(digest.digest()));
  }

  /**
   * Makes sure that the engine is unpacked. If two Hubs start at the same time, the second waits until the
   * first is done, because both lock the same file.
   *
   * @return the engine folder
   */
  private static Path ensureExtractedWorkspace(Bundle bundle) throws IOException {
    String version = readVersionLabel();
    Path installDir = installBase()
        .resolve(sanitize(version))
        .resolve(bundle.sha256().substring(0, 16));
    Files.createDirectories(installDir.getParent());
    Path lockPath = installDir.resolveSibling(installDir.getFileName() + ".lock");
    try (var channel = java.nio.channels.FileChannel.open(lockPath,
            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
         var lock = channel.lock()) {
      return extractLocked(bundle, version, installDir);
    }
  }

  /**
   * Unpacks the engine unless it is already there and complete. It is unpacked to a temporary folder first and
   * only then moved to its place, so an interrupted start leaves no half-finished engine behind.
   *
   * <p>If there is an engine in that place that is incomplete or changed, it is renamed and kept, because it
   * could contain the user's work. Call this only while holding the lock.
   *
   * @return the engine folder
   * @throws IOException if the engine can't be unpacked or lacks files for starting the editor or the player
   */
  private static Path extractLocked(Bundle bundle, String version, Path installDir) throws IOException {
    Path projectRoot = installDir.resolve("engine");
    Path marker = installDir.resolve(MARKER_FILE);

    if (looksReady(projectRoot, marker, bundle.sha256())) {
      return projectRoot;
    }

    Path staging = Files.createTempDirectory(installDir.getParent(), ".install-");
    try {
      unzip(bundle.zipFile(), staging);
      Path stagedRoot = staging.resolve("engine");
      ensureGradleWrapperExecutable(stagedRoot);
      if (!desktopReady(stagedRoot)) throw new IOException("Desktop files are incomplete. Reinstall Engine Hub.");
      writeMarker(staging.resolve(MARKER_FILE), version, bundle.sha256());
      Path backup = null;
      if (Files.exists(installDir)) {
        backup = installDir.resolveSibling(installDir.getFileName() + ".backup-" + java.util.UUID.randomUUID());
        Files.move(installDir, backup);
        System.err.println("Previous engine workspace preserved at " + backup);
      }
      try {
        Files.move(staging, installDir);
      } catch (IOException error) {
        if (backup != null && !Files.exists(installDir)) Files.move(backup, installDir);
        throw error;
      }
    } finally {
      if (Files.exists(staging)) deleteRecursively(staging);
    }
    return projectRoot;
  }

  /**
   * Unpacks the Gradle cache into the engine folder unless the same one is already there. An older cache is
   * deleted first.
   *
   * <p>Unlike {@link #ensureExtractedWorkspace}, this doesn't take the lock on the folder. If two Hubs start at
   * the same time, both can delete and unpack the cache at once.
   */
  private static void ensureExtractedGradleCache(Path projectRoot, Bundle cache) throws IOException {
    Path cacheHome = projectRoot.resolve(".jvn-gradle-user-home");
    Path marker = cacheHome.resolve(GRADLE_CACHE_MARKER_FILE);
    if (cacheReady(marker, cache.sha256())) {
      return;
    }
    deleteRecursively(cacheHome);
    Files.createDirectories(projectRoot);
    unzip(cache.zipFile(), projectRoot);
    ensureGradleCacheExecutables(cacheHome);
    writeGradleCacheMarker(marker, cache.sha256());
  }

  /**
   * Returns the folder that holds the unpacked engines: the one from the system property, from the environment
   * variable or in the user's home folder.
   */
  private static Path installBase() {
    String prop = System.getProperty(INSTALL_ROOT_PROPERTY);
    if (prop != null && !prop.isBlank()) {
      return Paths.get(prop).toAbsolutePath().normalize();
    }
    String env = System.getenv(INSTALL_ROOT_ENV);
    if (env != null && !env.isBlank()) {
      return Paths.get(env).toAbsolutePath().normalize();
    }
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "engine-hub").toAbsolutePath().normalize();
  }

  /**
   * Unpacks a zip file, overwriting files that exist.
   *
   * @throws IOException if an entry would be written outside of {@code destination}, or on any other failure
   */
  private static void unzip(Path zipFile, Path destination) throws IOException {
    try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(zipFile), StandardCharsets.UTF_8)) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        Path target = destination.resolve(entry.getName()).normalize();
        if (!target.startsWith(destination)) {
          throw new IOException("refusing to extract suspicious zip entry: " + entry.getName());
        }
        if (entry.isDirectory()) {
          Files.createDirectories(target);
        } else {
          Files.createDirectories(target.getParent());
          Files.copy(zip, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        zip.closeEntry();
      }
    }
  }

  /**
   * Returns whether a complete engine from the same zip file is already there. It also compares the checksums
   * of the files needed for starting the programs, which reads them completely.
   */
  private static boolean looksReady(Path projectRoot, Path marker, String sha256) {
    if (!Files.isDirectory(projectRoot) || !Files.isRegularFile(marker)) return false;
    if (!Files.isRegularFile(projectRoot.resolve("settings.gradle.kts"))) return false;
    if (!Files.isRegularFile(projectRoot.resolve(gradleWrapperName()))) return false;
    Properties props = new Properties();
    try (InputStream in = Files.newInputStream(marker)) {
      props.load(in);
    } catch (IOException e) {
      return false;
    }
    return sha256.equals(props.getProperty("sha256")) && desktopReady(projectRoot);
  }

  /**
   * Returns whether the prepared files for starting the editor and the player are all there and unchanged. The
   * list {@code .jvn-desktop/sha256.txt} has a checksum, two spaces and a file name in each line. It must name
   * {@code editor.args} and {@code runtime.args}.
   *
   * @param root engine folder
   * @return false also if the list is missing, damaged or names a file outside of its folder
   */
  static boolean desktopReady(Path root) {
    Path desktop = root.resolve(".jvn-desktop");
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      boolean editor = false;
      boolean runtime = false;
      for (String line : Files.readAllLines(desktop.resolve("sha256.txt"))) {
        if (line.length() < 67 || !line.startsWith("  ", 64)) return false;
        String name = line.substring(66);
        Path file = desktop.resolve(name).normalize();
        if (!file.startsWith(desktop) || !Files.isRegularFile(file)) return false;
        try (var input = new DigestInputStream(new BufferedInputStream(Files.newInputStream(file)), digest)) {
          input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        if (!HexFormat.of().formatHex(digest.digest()).equals(line.substring(0, 64))) return false;
        editor |= name.equals("editor.args");
        runtime |= name.equals("runtime.args");
      }
      return editor && runtime;
    } catch (IOException | NoSuchAlgorithmException e) {
      return false;
    }
  }

  /** Returns whether the Gradle cache with this checksum was already unpacked completely. */
  private static boolean cacheReady(Path marker, String sha256) {
    if (!Files.isRegularFile(marker)) return false;
    Properties props = new Properties();
    try (InputStream in = Files.newInputStream(marker)) {
      props.load(in);
    } catch (IOException e) {
      return false;
    }
    return sha256.equals(props.getProperty("sha256"));
  }

  /**
   * Marks the engine as unpacked completely. The checksum tells later starts which zip file it came from; the
   * other values are only for people who look at the file.
   */
  private static void writeMarker(Path marker, String version, String sha256) throws IOException {
    Properties props = new Properties();
    props.setProperty("version", version);
    props.setProperty("sha256", sha256);
    props.setProperty("projectRoot", marker.getParent().resolve("engine").toString());
    try (var out = Files.newBufferedWriter(marker, StandardCharsets.UTF_8)) {
      props.store(out, "JVN packaged engine workspace. Auto-generated.");
    }
  }

  /** Marks the Gradle cache as unpacked completely, like {@link #writeMarker}. */
  private static void writeGradleCacheMarker(Path marker, String sha256) throws IOException {
    Files.createDirectories(marker.getParent());
    Properties props = new Properties();
    props.setProperty("sha256", sha256);
    props.setProperty("gradleUserHome", marker.getParent().toString());
    try (var out = Files.newBufferedWriter(marker, StandardCharsets.UTF_8)) {
      props.store(out, "JVN packaged Gradle cache. Auto-generated.");
    }
  }

  /**
   * Makes the scripts of the engine executable, because a zip file unpacked by Java doesn't keep that. Does
   * nothing on Windows.
   */
  private static void ensureGradleWrapperExecutable(Path projectRoot) {
    if (isWindows()) return;
    Path wrapper = projectRoot.resolve("gradlew");
    if (Files.isRegularFile(wrapper)) {
      wrapper.toFile().setExecutable(true, false);
    }
    for (String script : List.of("jvnw", "scripts/launch-app.sh", "scripts/launch-hub.sh",
        "install-macos-launcher.sh", "install-linux-launcher.sh")) {
      Path path = projectRoot.resolve(script);
      if (Files.isRegularFile(path)) {
        path.toFile().setExecutable(true, false);
      }
    }
  }

  /**
   * Makes the programs of the Java installations in the Gradle cache executable. Does nothing on Windows or if
   * the cache has none.
   */
  private static void ensureGradleCacheExecutables(Path cacheHome) throws IOException {
    if (isWindows() || !Files.isDirectory(cacheHome)) return;
    Path jdks = cacheHome.resolve("jdks");
    if (!Files.isDirectory(jdks)) return;
    try (var walk = Files.walk(jdks)) {
      walk.filter(Files::isRegularFile)
          .filter(PackagedHubLauncher::isLikelyJdkExecutable)
          .forEach(path -> path.toFile().setExecutable(true, false));
    }
  }

  /**
   * Returns whether a file of a Java installation has to be executable: everything in a {@code bin} folder, and
   * the helper that Java uses to start processes.
   */
  private static boolean isLikelyJdkExecutable(Path path) {
    String normalized = path.toString().replace('\\', '/');
    String name = path.getFileName() == null ? "" : path.getFileName().toString();
    return normalized.contains("/bin/") || "jspawnhelper".equals(name);
  }

  /** Deletes a file or a folder with its content. A path that doesn't exist is ignored. */
  private static void deleteRecursively(Path path) throws IOException {
    if (!Files.exists(path)) return;
    try (var walk = Files.walk(path)) {
      List<Path> paths = walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList();
      for (Path item : paths) {
        Files.deleteIfExists(item);
      }
    }
  }

  /**
   * Returns the version of this Hub from its version file, otherwise from the jar's manifest, and otherwise
   * {@code dev}.
   */
  private static String readVersionLabel() {
    try (InputStream in = PackagedHubLauncher.class.getResourceAsStream("/com/jvn/hub/version.properties")) {
      if (in != null) {
        Properties props = new Properties();
        props.load(in);
        String version = props.getProperty("version");
        if (version != null && !version.isBlank()) return version.trim();
      }
    } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
      // Fall through to the manifest/default path.
    }
    String implementationVersion = PackagedHubLauncher.class.getPackage().getImplementationVersion();
    return implementationVersion == null || implementationVersion.isBlank() ? "dev" : implementationVersion.trim();
  }

  /** Returns a version as a name for a folder, with {@code -} in place of unsuitable characters. */
  private static String sanitize(String value) {
    String raw = value == null || value.isBlank() ? "dev" : value.trim();
    return raw.replaceAll("[^A-Za-z0-9._-]+", "-");
  }

  /** Returns the file name of the Gradle wrapper on this system. */
  private static String gradleWrapperName() {
    return isWindows() ? "gradlew.bat" : "gradlew";
  }

  /** Returns whether this is Windows. */
  private static boolean isWindows() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
  }

  /**
   * A zip file copied from the jar.
   *
   * @param zipFile temporary copy
   * @param sha256 checksum of its content in lower-case hexadecimal digits
   */
  private record Bundle(Path zipFile, String sha256) {
  }
}
