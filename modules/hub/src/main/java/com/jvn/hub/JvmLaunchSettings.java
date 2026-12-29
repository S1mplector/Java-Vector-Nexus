package com.jvn.hub;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;

/**
 * Memory settings for the Java processes that the Hub starts, such as the editor and games. They can't be
 * changed afterwards; the settings dialog creates a new object.
 *
 * <p>They are stored in two files in {@code ~/.jvn}. {@code jvm-launch.properties} is read again by the Hub.
 * {@code jvm-launch.args} has the finished JVM options, one per line, for the launch scripts and the Gradle
 * build files, which also use it when the programs are started without the Hub.
 */
final class JvmLaunchSettings {
  /** Smallest heap that can be set, in MiB. */
  static final int MIN_HEAP_MB = 128;
  /** Largest heap that can be set, in MiB. */
  static final int MAX_HEAP_MB = 131_072;

  private static final String KEY_INITIAL_HEAP_MB = "heap.initialMb";
  private static final String KEY_MAX_HEAP_MB = "heap.maxMb";
  private static final String KEY_COLLECTOR = "gc.collector";
  private static final String KEY_HEAP_DUMP = "oom.heapDump";
  private static final String KEY_EXIT_ON_OOM = "oom.exit";
  private static final String KEY_STRING_DEDUPLICATION = "memory.stringDeduplication";
  private static final String KEY_EXTRA_ARGS = "jvm.extraArgs";

  /** Garbage collector to use. */
  enum Collector {
    DEFAULT("JDK default", ""),
    G1("G1 (balanced)", "-XX:+UseG1GC"),
    ZGC("ZGC (low pause)", "-XX:+UseZGC"),
    SERIAL("Serial (low footprint)", "-XX:+UseSerialGC");

    private final String displayName;
    private final String argument;

    /**
     * Creates a choice.
     *
     * @param displayName name in the settings dialog
     * @param argument JVM option that selects it, or an empty text to leave the choice to the JVM
     */
    Collector(String displayName, String argument) {
      this.displayName = displayName;
      this.argument = argument;
    }

    /** Returns the JVM option that selects this collector, or an empty text for {@link #DEFAULT}. */
    String argument() { return argument; }

    @Override public String toString() { return displayName; }

    /** Returns the collector with a name in any case. A blank or unknown name gives {@link #DEFAULT}. */
    static Collector parse(String raw) {
      if (raw == null || raw.isBlank()) return DEFAULT;
      try {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
        return DEFAULT;
      }
    }
  }

  private final int initialHeapMb;
  private final int maxHeapMb;
  private final Collector collector;
  private final boolean heapDumpOnOutOfMemory;
  private final boolean exitOnOutOfMemory;
  private final boolean stringDeduplication;
  private final String extraJvmArgs;

  /**
   * Creates settings without checking them; {@link #validationError()} does that.
   *
   * @param initialHeapMb heap at the start in MiB, or 0 to leave it to the JVM
   * @param maxHeapMb largest heap in MiB, or 0 to leave it to the JVM
   * @param collector garbage collector; {@code null} counts as {@link Collector#DEFAULT}
   * @param heapDumpOnOutOfMemory whether to write the heap to a file when memory runs out
   * @param exitOnOutOfMemory whether to end the process when memory runs out
   * @param stringDeduplication whether equal strings share their memory; it needs G1 or ZGC
   * @param extraJvmArgs more options in one line, separated by spaces; {@code null} counts as none
   */
  JvmLaunchSettings(
      int initialHeapMb,
      int maxHeapMb,
      Collector collector,
      boolean heapDumpOnOutOfMemory,
      boolean exitOnOutOfMemory,
      boolean stringDeduplication,
      String extraJvmArgs
  ) {
    this.initialHeapMb = initialHeapMb;
    this.maxHeapMb = maxHeapMb;
    this.collector = collector == null ? Collector.DEFAULT : collector;
    this.heapDumpOnOutOfMemory = heapDumpOnOutOfMemory;
    this.exitOnOutOfMemory = exitOnOutOfMemory;
    this.stringDeduplication = stringDeduplication;
    this.extraJvmArgs = extraJvmArgs == null ? "" : extraJvmArgs.trim();
  }

  /** Returns settings that leave everything to the JVM. */
  static JvmLaunchSettings defaults() {
    return new JvmLaunchSettings(0, 0, Collector.DEFAULT, false, false, false, "");
  }

  /** Returns the file in the user's home folder from which the Hub reads the settings. */
  static Path defaultSettingsFile() {
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "jvm-launch.properties");
  }

  /**
   * Returns the file in the user's home folder from which the launch scripts and build files read the JVM
   * options.
   */
  static Path defaultArgumentsFile() {
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "jvm-launch.args");
  }

  /** Returns the folder in the user's home folder for heap dumps. */
  static Path defaultHeapDumpDirectory() {
    return Paths.get(System.getProperty("user.home", "."), ".jvn", "heap-dumps");
  }

  /**
   * Reads saved settings. A missing or unreadable file gives the defaults. A single value that can't be read or
   * is out of range gets its default. If the values don't fit together, such as an initial heap above the
   * largest one, all of them are replaced by the defaults.
   */
  static JvmLaunchSettings load(Path file) {
    JvmLaunchSettings defaults = defaults();
    if (file == null || !Files.isRegularFile(file)) return defaults;
    Properties properties = new Properties();
    try (Reader input = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      properties.load(input);
    } catch (IOException | IllegalArgumentException ignored) {
      return defaults;
    }
    JvmLaunchSettings loaded = new JvmLaunchSettings(
        parseHeap(properties.getProperty(KEY_INITIAL_HEAP_MB), 0),
        parseHeap(properties.getProperty(KEY_MAX_HEAP_MB), 0),
        Collector.parse(properties.getProperty(KEY_COLLECTOR)),
        parseBoolean(properties.getProperty(KEY_HEAP_DUMP), false),
        parseBoolean(properties.getProperty(KEY_EXIT_ON_OOM), false),
        parseBoolean(properties.getProperty(KEY_STRING_DEDUPLICATION), false),
        properties.getProperty(KEY_EXTRA_ARGS, ""));
    return loaded.validationError().isEmpty() ? loaded : defaults;
  }

  /**
   * Writes the settings for the Hub, creating the folder if necessary.
   *
   * @throws IllegalArgumentException if {@link #validationError()} finds a problem or {@code file} is
   *     {@code null}
   * @throws IOException if the file can't be written
   */
  void save(Path file) throws IOException {
    Optional<String> error = validationError();
    if (error.isPresent()) throw new IllegalArgumentException(error.get());
    if (file == null) throw new IllegalArgumentException("Settings file is required.");
    Files.createDirectories(file.toAbsolutePath().getParent());
    Properties properties = new Properties();
    properties.setProperty(KEY_INITIAL_HEAP_MB, Integer.toString(initialHeapMb));
    properties.setProperty(KEY_MAX_HEAP_MB, Integer.toString(maxHeapMb));
    properties.setProperty(KEY_COLLECTOR, collector.name().toLowerCase(Locale.ROOT));
    properties.setProperty(KEY_HEAP_DUMP, Boolean.toString(heapDumpOnOutOfMemory));
    properties.setProperty(KEY_EXIT_ON_OOM, Boolean.toString(exitOnOutOfMemory));
    properties.setProperty(KEY_STRING_DEDUPLICATION, Boolean.toString(stringDeduplication));
    properties.setProperty(KEY_EXTRA_ARGS, extraJvmArgs);
    try (var output = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
      properties.store(output, "JVN application JVM launch settings. Auto-generated.");
    }
  }

  /**
   * Writes the finished JVM options, one per line, for the programs that read them at a start. It replaces the
   * file, which is empty if everything is left to the JVM.
   *
   * @param heapDumpDirectory folder for heap dumps, or {@code null} for the default one
   * @throws IllegalArgumentException if {@link #validationError()} finds a problem or {@code file} is
   *     {@code null}
   * @throws IOException if the file can't be written
   */
  void writeArguments(Path file, Path heapDumpDirectory) throws IOException {
    Optional<String> error = validationError();
    if (error.isPresent()) throw new IllegalArgumentException(error.get());
    if (file == null) throw new IllegalArgumentException("Arguments file is required.");
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.write(file, jvmArguments(heapDumpDirectory), StandardCharsets.UTF_8);
  }

  /**
   * Returns the JVM options for these settings, the extra ones last. Values that are left to the JVM add no
   * option.
   *
   * @param heapDumpDirectory folder for heap dumps, or {@code null} for the default one
   */
  List<String> jvmArguments(Path heapDumpDirectory) {
    List<String> arguments = new ArrayList<>();
    if (initialHeapMb > 0) arguments.add("-Xms" + initialHeapMb + "m");
    if (maxHeapMb > 0) arguments.add("-Xmx" + maxHeapMb + "m");
    if (!collector.argument().isBlank()) arguments.add(collector.argument());
    if (heapDumpOnOutOfMemory) {
      arguments.add("-XX:+HeapDumpOnOutOfMemoryError");
      Path directory = heapDumpDirectory == null ? defaultHeapDumpDirectory() : heapDumpDirectory;
      arguments.add("-XX:HeapDumpPath=" + directory.toAbsolutePath());
    }
    if (exitOnOutOfMemory) arguments.add("-XX:+ExitOnOutOfMemoryError");
    if (stringDeduplication) arguments.add("-XX:+UseStringDeduplication");
    arguments.addAll(splitArguments(extraJvmArgs));
    return List.copyOf(arguments);
  }

  /**
   * Returns the first problem in these settings as a text for the user, or an empty result if they can be used.
   * Extra options that set something for which there is a separate field are rejected, because the two could
   * contradict each other.
   */
  Optional<String> validationError() {
    if (!validHeap(initialHeapMb)) {
      return Optional.of("Initial heap must be 0 (automatic) or between "
          + MIN_HEAP_MB + " and " + MAX_HEAP_MB + " MiB.");
    }
    if (!validHeap(maxHeapMb)) {
      return Optional.of("Maximum heap must be 0 (automatic) or between "
          + MIN_HEAP_MB + " and " + MAX_HEAP_MB + " MiB.");
    }
    if (initialHeapMb > 0 && maxHeapMb > 0 && initialHeapMb > maxHeapMb) {
      return Optional.of("Initial heap cannot be greater than maximum heap.");
    }
    if (stringDeduplication && collector != Collector.G1 && collector != Collector.ZGC) {
      return Optional.of("String deduplication requires explicitly selecting G1 or ZGC.");
    }
    if (extraJvmArgs.indexOf('\n') >= 0 || extraJvmArgs.indexOf('\r') >= 0) {
      return Optional.of("Extra JVM arguments cannot contain line breaks.");
    }
    if (!hasBalancedQuotes(extraJvmArgs)) {
      return Optional.of("Extra JVM arguments contain an unmatched quote.");
    }
    for (String argument : splitArguments(extraJvmArgs)) {
      if (isManagedArgument(argument)) {
        return Optional.of("Configure " + argument + " with the dedicated memory controls instead of Extra JVM arguments.");
      }
    }
    return Optional.empty();
  }

  /**
   * Returns a short description for the menu. It leaves out the extra options, string deduplication and ending
   * the process.
   */
  String summary() {
    String heap = initialHeapMb == 0 && maxHeapMb == 0
        ? "Heap automatic"
        : "Heap " + (initialHeapMb == 0 ? "auto" : initialHeapMb + " MiB")
            + " → " + (maxHeapMb == 0 ? "auto" : maxHeapMb + " MiB");
    return heap + " · " + collector + " · OOM dump " + (heapDumpOnOutOfMemory ? "on" : "off");
  }

  /** Returns the heap at the start in MiB, or 0 if it is left to the JVM. */
  int initialHeapMb() { return initialHeapMb; }
  /** Returns the largest heap in MiB, or 0 if it is left to the JVM. */
  int maxHeapMb() { return maxHeapMb; }
  /** Returns the garbage collector, never {@code null}. */
  Collector collector() { return collector; }
  /** Returns whether the heap is written to a file when memory runs out. */
  boolean heapDumpOnOutOfMemory() { return heapDumpOnOutOfMemory; }
  /** Returns whether the process ends when memory runs out. */
  boolean exitOnOutOfMemory() { return exitOnOutOfMemory; }
  /** Returns whether equal strings share their memory. */
  boolean stringDeduplication() { return stringDeduplication; }
  /** Returns the extra options as the user typed them, without spaces around them. */
  String extraJvmArgs() { return extraJvmArgs; }

  /**
   * Splits a line into options at spaces, much like a shell does. Text in single or double quotes stays
   * together, and the quotes are removed. Outside of single quotes, a backslash is removed and the character
   * after it is taken as it is. The backslashes of a Windows path must therefore be doubled or in single
   * quotes.
   *
   * @param raw the line; {@code null} or blank gives an empty list
   * @return an unmodifiable list without empty options
   */
  static List<String> splitArguments(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<String> output = new ArrayList<>();
    StringBuilder current = new StringBuilder();
    boolean singleQuoted = false;
    boolean doubleQuoted = false;
    boolean escaping = false;
    for (int index = 0; index < raw.length(); index++) {
      char character = raw.charAt(index);
      if (escaping) {
        current.append(character);
        escaping = false;
      } else if (character == '\\' && !singleQuoted) {
        escaping = true;
      } else if (character == '\'' && !doubleQuoted) {
        singleQuoted = !singleQuoted;
      } else if (character == '"' && !singleQuoted) {
        doubleQuoted = !doubleQuoted;
      } else if (Character.isWhitespace(character) && !singleQuoted && !doubleQuoted) {
        if (current.length() > 0) {
          output.add(current.toString());
          current.setLength(0);
        }
      } else {
        current.append(character);
      }
    }
    if (escaping) current.append('\\');
    if (current.length() > 0) output.add(current.toString());
    return List.copyOf(output);
  }

  /** Returns whether a heap size is 0 or in the allowed range. */
  private static boolean validHeap(int value) {
    return value == 0 || value >= MIN_HEAP_MB && value <= MAX_HEAP_MB;
  }

  /** Reads a heap size. Text that isn't a number, and a size that isn't allowed, give the fallback. */
  private static int parseHeap(String raw, int fallback) {
    try {
      int value = Integer.parseInt(raw == null ? "" : raw.trim());
      return validHeap(value) ? value : fallback;
    } catch (NumberFormatException ignored) {
      return fallback;
    }
  }

  /** Reads a yes or no value in one of the usual spellings, in any case. Anything else gives the fallback. */
  private static boolean parseBoolean(String raw, boolean fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    return switch (raw.trim().toLowerCase(Locale.ROOT)) {
      case "true", "1", "yes", "on" -> true;
      case "false", "0", "no", "off" -> false;
      default -> fallback;
    };
  }

  /** Returns whether an option sets something that has its own field here. */
  private static boolean isManagedArgument(String argument) {
    String normalized = argument == null ? "" : argument.trim();
    return normalized.startsWith("-Xms")
        || normalized.startsWith("-Xmx")
        || normalized.startsWith("-XX:InitialHeapSize=")
        || normalized.startsWith("-XX:MaxHeapSize=")
        || normalized.matches("-XX:[+-]Use[A-Za-z0-9]+GC")
        || normalized.startsWith("-XX:HeapDumpPath=")
        || normalized.equals("-XX:+HeapDumpOnOutOfMemoryError")
        || normalized.equals("-XX:-HeapDumpOnOutOfMemoryError")
        || normalized.equals("-XX:+ExitOnOutOfMemoryError")
        || normalized.equals("-XX:-ExitOnOutOfMemoryError")
        || normalized.equals("-XX:+UseStringDeduplication")
        || normalized.equals("-XX:-UseStringDeduplication");
  }

  /** Returns whether every quote is closed, by the rules of {@link #splitArguments}. */
  private static boolean hasBalancedQuotes(String raw) {
    boolean singleQuoted = false;
    boolean doubleQuoted = false;
    boolean escaping = false;
    for (int index = 0; raw != null && index < raw.length(); index++) {
      char character = raw.charAt(index);
      if (escaping) {
        escaping = false;
      } else if (character == '\\' && !singleQuoted) {
        escaping = true;
      } else if (character == '\'' && !doubleQuoted) {
        singleQuoted = !singleQuoted;
      } else if (character == '"' && !singleQuoted) {
        doubleQuoted = !doubleQuoted;
      }
    }
    return !singleQuoted && !doubleQuoted;
  }
}
