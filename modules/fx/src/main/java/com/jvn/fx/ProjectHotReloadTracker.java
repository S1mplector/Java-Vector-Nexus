package com.jvn.fx;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Notices changed files in a project while its game runs, and reports which parts must be reloaded.
 *
 * <p>It uses the operating system's file watching or, where that fails, compares the files at each poll.
 * {@link FxLauncher} calls {@link #poll} while the game runs and reloads scripts, menus, interface, phone,
 * assets or texts, whichever the returned {@link ChangeSet} names. The tracker itself reloads nothing.
 *
 * <p>One file can belong to several parts; {@code jvn.project}, for example, concerns scripts, interface and
 * texts. Use the tracker on one thread and close it to end the watching.
 */
final class ProjectHotReloadTracker implements AutoCloseable {
  private static final Logger log = LoggerFactory.getLogger(ProjectHotReloadTracker.class);
  /** Shortest time between two polls that really look for changes. */
  private static final long DEFAULT_POLL_INTERVAL_MS = 400L;
  /** The answer when nothing changed or a poll came too early. */
  private static final ChangeSet NO_CHANGES = new ChangeSet(false, false, false, false, false, false);
  /** Asks the operating system to report changes quickly, where Java has such an option. */
  private static final WatchEvent.Modifier[] WATCH_MODIFIERS = loadWatchModifiers();

  /**
   * The parts of a project that changed since the last poll.
   *
   * @param scriptsChanged a script or the project file changed
   * @param menuChanged a file in the menu configuration changed
   * @param uiChanged the dialogue layout, the story settings or the project file changed
   * @param phoneChanged the phone's configuration changed
   * @param assetsChanged an image, sound, font or other asset changed
   * @param localizationChanged a text table in {@code game/strings} or {@code strings}, or the project file
   *     changed; {@code config/locales} isn't watched
   */
  record ChangeSet(
      boolean scriptsChanged,
      boolean menuChanged,
      boolean uiChanged,
      boolean phoneChanged,
      boolean assetsChanged,
      boolean localizationChanged
  ) {
    /** Returns whether any part changed. */
    boolean hasChanges() {
      return scriptsChanged || menuChanged || uiChanged || phoneChanged || assetsChanged || localizationChanged;
    }
  }

  /**
   * The state of a group of files as one number. Paths, times of change and sizes go into it, so any change to
   * them gives another number.
   */
  private record Snapshot(long hash) {
  }

  /** The parts of a project that can be reloaded separately, one for each value of {@link ChangeSet}. */
  private enum Category {
    SCRIPTS,
    MENU,
    UI,
    PHONE,
    ASSETS,
    LOCALIZATION
  }

  /**
   * A file or folder of the project and the parts that must be reloaded when something in it changes.
   *
   * @param relativePath path relative to the project, with forward slashes
   * @param categories the parts it belongs to
   */
  private record WatchTarget(String relativePath, EnumSet<Category> categories) {
  }

  /**
   * Everything that is watched. The same paths are listed again in {@link #initializeSnapshots} and
   * {@link #pollSnapshots}, which are used where watching doesn't work, so a new path must be added in all
   * three.
   */
  private static final List<WatchTarget> WATCH_TARGETS = List.of(
      target("jvn.project", Category.SCRIPTS, Category.UI, Category.LOCALIZATION),
      target("scripts", Category.SCRIPTS),
      target("game/scripts", Category.SCRIPTS),
      target("config/menu", Category.MENU),
      target("config/ui/dialogue.layout", Category.UI),
      target("config/vn/dialogue.layout", Category.UI),
      target("dialogue.layout", Category.UI),
      target("config/settings/vn.settings", Category.UI),
      target("config/vn.settings", Category.UI),
      target("vn.settings", Category.UI),
      target("config/phone/phone.properties", Category.PHONE),
      target("game/config/phone/phone.properties", Category.PHONE),
      target("assets", Category.ASSETS),
      target("images", Category.ASSETS),
      target("audio", Category.ASSETS),
      target("fonts", Category.ASSETS),
      target("game/images", Category.ASSETS),
      target("game/audio", Category.ASSETS),
      target("game/fonts", Category.ASSETS),
      target("game/strings", Category.LOCALIZATION),
      target("strings", Category.LOCALIZATION)
  );

  private final File projectRoot;
  private final Path projectRootPath;
  private final long pollIntervalNs;
  private final WatchService watchService;
  /** The folder that each registration with the operating system stands for. */
  private final Map<WatchKey, Path> watchDirectories = new HashMap<>();
  /** Folders that are already registered, so that none is registered twice. */
  private final Set<Path> registeredDirectories = new HashSet<>();
  /** Parts that changed and haven't been reported yet. */
  private final EnumSet<Category> dirtyCategories = EnumSet.noneOf(Category.class);
  private long lastPollNs;
  private Snapshot scriptsSnapshot;
  private Snapshot menuSnapshot;
  private Snapshot uiSnapshot;
  private Snapshot phoneSnapshot;
  private Snapshot assetsSnapshot;
  private Snapshot localizationSnapshot;

  /**
   * Starts watching, or remembers the state of all files if watching isn't possible.
   *
   * @param pollIntervalMs shortest time between two polls; less than 100 milliseconds counts as 100
   */
  private ProjectHotReloadTracker(File projectRoot, long pollIntervalMs) {
    this.projectRoot = projectRoot;
    this.projectRootPath = projectRoot == null ? null : projectRoot.toPath().toAbsolutePath().normalize();
    this.pollIntervalNs = Math.max(100L, pollIntervalMs) * 1_000_000L;
    this.lastPollNs = 0L;
    this.watchService = initializeWatchService();
    if (watchService == null) {
      initializeSnapshots();
    }
  }

  /** Starts watching a project folder. Returns {@code null} if it isn't a folder. */
  static ProjectHotReloadTracker create(File projectRoot) {
    if (projectRoot == null || !projectRoot.isDirectory()) return null;
    return new ProjectHotReloadTracker(projectRoot, DEFAULT_POLL_INTERVAL_MS);
  }

  /**
   * Returns the changes since the last poll. Polls that follow each other too quickly report nothing; their
   * changes are reported later.
   *
   * @param nowNs current time in nanoseconds
   */
  ChangeSet poll(long nowNs) {
    if (watchService != null) {
      return pollWatchService(nowNs);
    }
    return pollSnapshots(nowNs);
  }

  @Override
  public void close() {
    if (watchService == null) return;
    watchDirectories.clear();
    registeredDirectories.clear();
    dirtyCategories.clear();
    closeQuietly(watchService);
  }

  /**
   * Reports what the operating system announced since the last poll and forgets it. If the interval isn't over
   * yet, nothing is read and the changes stay for the next poll.
   */
  private ChangeSet pollWatchService(long nowNs) {
    if (nowNs > 0 && lastPollNs > 0 && nowNs - lastPollNs < pollIntervalNs) {
      return NO_CHANGES;
    }
    lastPollNs = nowNs;
    drainWatchEvents();
    if (dirtyCategories.isEmpty()) {
      return NO_CHANGES;
    }
    ChangeSet changes = new ChangeSet(
        dirtyCategories.contains(Category.SCRIPTS),
        dirtyCategories.contains(Category.MENU),
        dirtyCategories.contains(Category.UI),
        dirtyCategories.contains(Category.PHONE),
        dirtyCategories.contains(Category.ASSETS),
        dirtyCategories.contains(Category.LOCALIZATION)
    );
    dirtyCategories.clear();
    return changes;
  }

  /**
   * Compares all files with their state at the last poll. This reads every folder on the list completely, which
   * takes time in large projects.
   */
  private ChangeSet pollSnapshots(long nowNs) {
    if (nowNs > 0 && lastPollNs > 0 && nowNs - lastPollNs < pollIntervalNs) {
      return NO_CHANGES;
    }
    lastPollNs = nowNs;

    Snapshot nextScripts = snapshot(paths("jvn.project", "scripts", "game/scripts"));
    Snapshot nextMenu = snapshot(paths("config/menu"));
    Snapshot nextUi = snapshot(paths(
        "jvn.project",
        "config/ui/dialogue.layout",
        "config/vn/dialogue.layout",
        "dialogue.layout",
        "config/settings/vn.settings",
        "config/vn.settings",
        "vn.settings"
    ));
    Snapshot nextPhone = snapshot(paths("config/phone/phone.properties", "game/config/phone/phone.properties"));
    Snapshot nextAssets = snapshot(paths("assets", "images", "audio", "fonts", "game/images", "game/audio", "game/fonts"));
    Snapshot nextLocalization = snapshot(paths("jvn.project", "game/strings", "strings"));

    boolean scriptsChanged = nextScripts.hash() != scriptsSnapshot.hash();
    boolean menuChanged = nextMenu.hash() != menuSnapshot.hash();
    boolean uiChanged = nextUi.hash() != uiSnapshot.hash();
    boolean phoneChanged = nextPhone.hash() != phoneSnapshot.hash();
    boolean assetsChanged = nextAssets.hash() != assetsSnapshot.hash();
    boolean localizationChanged = nextLocalization.hash() != localizationSnapshot.hash();

    scriptsSnapshot = nextScripts;
    menuSnapshot = nextMenu;
    uiSnapshot = nextUi;
    phoneSnapshot = nextPhone;
    assetsSnapshot = nextAssets;
    localizationSnapshot = nextLocalization;

    return new ChangeSet(
        scriptsChanged,
        menuChanged,
        uiChanged,
        phoneChanged,
        assetsChanged,
        localizationChanged
    );
  }

  /**
   * Registers the project folder and everything below it with the operating system.
   *
   * @return {@code null} if that fails, after a warning in the log; the files are then compared instead
   */
  private WatchService initializeWatchService() {
    if (projectRootPath == null) return null;
    WatchService watcher = null;
    try {
      watcher = FileSystems.getDefault().newWatchService();
      registerRecursively(watcher, projectRootPath);
      return watcher;
    } catch (Exception e) {
      log.warn("Could not watch {} for changes; its files are compared instead, which is slower", projectRootPath, e);
      closeQuietly(watcher);
      return null;
    }
  }

  /** Remembers the current state of all files as the starting point for {@link #pollSnapshots}. */
  private void initializeSnapshots() {
    this.scriptsSnapshot = snapshot(paths(
        "jvn.project",
        "scripts",
        "game/scripts"
    ));
    this.menuSnapshot = snapshot(paths(
        "config/menu"
    ));
    this.uiSnapshot = snapshot(paths(
        "jvn.project",
        "config/ui/dialogue.layout",
        "config/vn/dialogue.layout",
        "dialogue.layout",
        "config/settings/vn.settings",
        "config/vn.settings",
        "vn.settings"
    ));
    this.phoneSnapshot = snapshot(paths(
        "config/phone/phone.properties",
        "game/config/phone/phone.properties"
    ));
    this.assetsSnapshot = snapshot(paths(
        "assets",
        "images",
        "audio",
        "fonts",
        "game/images",
        "game/audio",
        "game/fonts"
    ));
    this.localizationSnapshot = snapshot(paths(
        "jvn.project",
        "game/strings",
        "strings"
    ));
  }

  /** Turns paths relative to the project into complete ones. They don't have to exist. */
  private List<Path> paths(String... relatives) {
    List<Path> resolved = new ArrayList<>();
    if (projectRootPath == null || relatives == null) return resolved;
    for (String relative : relatives) {
      if (relative == null || relative.isBlank()) continue;
      resolved.add(projectRootPath.resolve(relative).normalize());
    }
    return resolved;
  }

  /** Processes all events that have arrived, without waiting for more, and marks the parts that they concern. */
  private void drainWatchEvents() {
    if (watchService == null) return;
    boolean requiresResync = false;
    WatchKey key;
    while ((key = watchService.poll()) != null) {
      Path watchedDirectory = watchDirectories.get(key);
      if (watchedDirectory == null) {
        requiresResync = true;
      }
      for (WatchEvent<?> event : key.pollEvents()) {
        WatchEvent.Kind<?> kind = event.kind();
        if (kind == StandardWatchEventKinds.OVERFLOW) {
          markAllDirty();
          requiresResync = true;
          continue;
        }
        if (watchedDirectory == null) {
          requiresResync = true;
          continue;
        }
        Path changedPath = watchedDirectory.resolve(cast(event).context()).normalize();
        markDirty(changedPath);
        if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
          registerRecursivelyIfDirectory(changedPath);
        }
      }
      if (!key.reset()) {
        Path removed = watchDirectories.remove(key);
        if (removed != null) {
          registeredDirectories.remove(removed);
        }
        requiresResync = true;
      }
    }
    if (requiresResync) {
      resyncWatches();
    }
  }

  /**
   * Drops all registrations and registers every folder again. This is needed when events were lost or a watched
   * folder disappeared.
   */
  private void resyncWatches() {
    if (watchService == null || projectRootPath == null || !Files.isDirectory(projectRootPath)) return;
    for (WatchKey key : new ArrayList<>(watchDirectories.keySet())) {
      key.cancel();
    }
    watchDirectories.clear();
    registeredDirectories.clear();
    try {
      registerRecursively(watchService, projectRootPath);
    } catch (Exception e) {
      log.warn("Could not watch {} for changes; hot reload may miss edits", projectRootPath, e);
    }
  }

  /**
   * Watches a path that has just appeared, if it is a folder, together with the folders in it. If that fails,
   * every part counts as changed, because changes in there might go unnoticed.
   */
  private void registerRecursivelyIfDirectory(Path path) {
    if (watchService == null || path == null || !Files.isDirectory(path)) return;
    try {
      registerRecursively(watchService, path);
    } catch (Exception e) {
      log.warn("Could not watch the new folder {}; hot reload may miss edits in it", path, e);
      markAllDirty();
    }
  }

  /** Registers a folder and all folders below it. */
  private void registerRecursively(WatchService watcher, Path root) throws IOException {
    if (watcher == null || root == null || !Files.isDirectory(root)) return;
    Files.walkFileTree(root, new java.nio.file.SimpleFileVisitor<>() {
      @Override
      public java.nio.file.FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
        registerDirectory(watcher, dir);
        return java.nio.file.FileVisitResult.CONTINUE;
      }
    });
  }

  /** Registers one folder unless it is registered already. */
  private void registerDirectory(WatchService watcher, Path directory) throws IOException {
    if (watcher == null || directory == null || !Files.isDirectory(directory) || !registeredDirectories.add(directory)) {
      return;
    }
    WatchKey key = WATCH_MODIFIERS.length == 0
        ? directory.register(
            watcher,
            StandardWatchEventKinds.ENTRY_CREATE,
            StandardWatchEventKinds.ENTRY_DELETE,
            StandardWatchEventKinds.ENTRY_MODIFY
        )
        : directory.register(
            watcher,
            new WatchEvent.Kind<?>[] {
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY
            },
            WATCH_MODIFIERS
        );
    watchDirectories.put(key, directory);
  }

  /** Casts an event to the type that events of folders have. File watching only gives an event of unknown type. */
  @SuppressWarnings("unchecked")
  private static WatchEvent<Path> cast(WatchEvent<?> event) {
    return (WatchEvent<Path>) event;
  }

  /** Marks the parts that a changed path belongs to. Paths outside of the project are ignored. */
  private void markDirty(Path absolutePath) {
    if (absolutePath == null || projectRootPath == null) return;
    Path normalizedAbsolute = absolutePath.toAbsolutePath().normalize();
    if (!normalizedAbsolute.startsWith(projectRootPath)) return;
    String relativePath = normalize(projectRootPath.relativize(normalizedAbsolute));
    if (relativePath.isEmpty()) return;
    for (WatchTarget target : WATCH_TARGETS) {
      if (isRelatedPath(relativePath, target.relativePath())) {
        dirtyCategories.addAll(target.categories());
      }
    }
  }

  /** Marks every part as changed, for when it isn't known what happened. */
  private void markAllDirty() {
    dirtyCategories.addAll(EnumSet.allOf(Category.class));
  }

  /** Returns whether a change of one path can concern the other: they are the same, or one contains the other. */
  private static boolean isRelatedPath(String changedPath, String watchedPath) {
    return changedPath.equals(watchedPath)
        || changedPath.startsWith(watchedPath + "/")
        || watchedPath.startsWith(changedPath + "/");
  }

  /** Creates an entry for {@link #WATCH_TARGETS}. */
  private static WatchTarget target(String relativePath, Category... categories) {
    EnumSet<Category> categorySet = EnumSet.noneOf(Category.class);
    for (Category category : categories) {
      categorySet.add(category);
    }
    return new WatchTarget(normalize(relativePath), categorySet);
  }

  /** Writes a path the way the watch list does, with forward slashes. */
  private static String normalize(Path path) {
    return normalize(path == null ? null : path.toString());
  }

  /**
   * Writes a path the way the watch list does: forward slashes, no {@code ./} at the start and no slash at the
   * end.
   */
  private static String normalize(String path) {
    if (path == null || path.isBlank()) return "";
    String normalized = path.replace('\\', '/');
    while (normalized.startsWith("./")) {
      normalized = normalized.substring(2);
    }
    while (normalized.endsWith("/")) {
      normalized = normalized.substring(0, normalized.length() - 1);
    }
    return normalized;
  }

  /** Closes the watching. {@code null} and errors are ignored. */
  private static void closeQuietly(WatchService watcher) {
    if (watcher == null) return;
    try {
      watcher.close();
    } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
    }
  }

  /**
   * Finds Java's option for quick file watching. It isn't part of the official interface, so it is looked up by
   * name; without it the array is empty.
   */
  @SuppressWarnings({"rawtypes", "unchecked"})
  private static WatchEvent.Modifier[] loadWatchModifiers() {
    try {
      Class<? extends Enum> modifierClass = Class.forName("com.sun.nio.file.SensitivityWatchEventModifier")
          .asSubclass(Enum.class);
      WatchEvent.Modifier high = (WatchEvent.Modifier) Enum.valueOf(modifierClass, "HIGH");
      return new WatchEvent.Modifier[] { high };
    } catch (Exception ignored) {
      // reason: only some Java versions have this faster way of watching; the normal way works too
      return new WatchEvent.Modifier[0];
    }
  }

  /** Computes the state of these files and of all files in these folders. Missing ones don't contribute. */
  private static Snapshot snapshot(List<Path> paths) {
    List<Path> files = new ArrayList<>();
    if (paths != null) {
      for (Path path : paths) {
        collect(path, files);
      }
    }
    files.sort(Comparator.comparing(Path::toString));
    long hash = 1469598103934665603L;
    for (Path file : files) {
      hash ^= file.toString().hashCode();
      hash *= 1099511628211L;
      try {
        hash ^= Files.getLastModifiedTime(file).toMillis();
        hash *= 1099511628211L;
        if (Files.isRegularFile(file)) {
          hash ^= Files.size(file);
          hash *= 1099511628211L;
        }
      } catch (Exception ignored) {
        // reason: the file was removed just now, which the next comparison notices
      }
    }
    return new Snapshot(hash);
  }

  /** Adds a file, or all files below a folder, to the list. A missing path adds nothing. */
  private static void collect(Path path, List<Path> files) {
    if (path == null || files == null || !Files.exists(path)) return;
    if (Files.isRegularFile(path)) {
      files.add(path);
      return;
    }
    if (!Files.isDirectory(path)) return;
    try (var stream = Files.walk(path)) {
      stream.filter(Files::isRegularFile).forEach(files::add);
    } catch (Exception e) {
      // This runs again and again, and a folder can disappear while it is being read.
      log.debug("Could not read all of {} while looking for changes: {}", path, e.toString());
    }
  }
}
