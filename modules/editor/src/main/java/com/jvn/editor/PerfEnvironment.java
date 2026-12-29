package com.jvn.editor;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.tools.ToolProvider;

/**
 * The Java, Gradle and project facts shown beside the editor's performance figures. They are read once and
 * don't change by themselves.
 *
 * @param javaText description of the running Java for the tooltip
 * @param gradleText description of the Gradle setup and the project for the tooltip
 * @param javaChip short text with the running Java version and the one the project is built with
 * @param jdkChip {@code JDK}, or {@code JRE} if there is no compiler
 * @param gradleChip short text with the Gradle version
 * @param projectShapeChip short text with the number of modules
 */
record PerfEnvironment(
    String javaText,
    String gradleText,
    String javaChip,
    String jdkChip,
    String gradleChip,
    String projectShapeChip) {
  /** Largest number that is counted. More would only take time. */
  private static final int COUNT_LIMIT = 999;

  /** Reads the current facts. Gradle settings come from the project if its folder exists, otherwise from the workspace. */
  static PerfEnvironment capture(File projectRoot, File workspaceRoot) {
    File buildRoot = firstExistingDirectory(projectRoot, workspaceRoot);
    String toolchain = gradleProperty(buildRoot, "javaVersion");
    String runtime = cleanProperty("java.runtime.version", cleanProperty("java.version", "?"));
    String compiler = ToolProvider.getSystemJavaCompiler() == null ? "JRE" : "JDK";
    String java = javaRuntimeSummary(buildRoot, runtime, toolchain, compiler);
    GradleSummary gradleSummary = gradleSummary(buildRoot, projectRoot);
    String javaMajor = javaFeatureVersion(runtime);
    String target = toolchain == null || toolchain.isBlank() ? "" : " -> " + toolchain;
    return new PerfEnvironment(
        java,
        gradleSummary.text(),
        "Java " + javaMajor + target,
        compiler,
        "Gradle " + gradleSummary.wrapper(),
        gradleSummary.shape().chipText());
  }

  /** Describes the running Java: version, build target, JDK or JRE, vendor and location. */
  private static String javaRuntimeSummary(File root, String runtime, String toolchain, String compiler) {
    String vendor = cleanProperty("java.vendor", "unknown vendor");
    String vm = cleanProperty("java.vm.name", "VM");
    String home = cleanProperty("java.home", "");
    String target = toolchain == null || toolchain.isBlank() ? "" : " target " + toolchain;
    return "Java " + runtime + target + " | " + compiler + " | " + vendor + " " + vm
        + (home.isBlank() ? "" : " | " + compactHome(home));
  }

  /** Describes the Gradle setup of {@code root} and the size of the project, or of {@code root} without one. */
  private static GradleSummary gradleSummary(File root, File projectRoot) {
    String wrapper = gradleWrapperVersion(root);
    String jvmArgs = gradleProperty(root, "org.gradle.jvmargs");
    String cache = booleanGradleProperty(root, "org.gradle.caching") ? "cache on" : "cache off";
    String parallel = booleanGradleProperty(root, "org.gradle.parallel") ? "parallel on" : "parallel off";
    String autoJdk = booleanGradleProperty(root, "org.gradle.java.installations.auto-download")
        ? "JDK auto-download on"
        : "JDK auto-download off";
    ProjectShape shape = ProjectShape.capture(projectRoot == null ? root : projectRoot);
    String wrapperText = wrapper == null ? "?" : wrapper;
    String text = "Gradle " + wrapperText
        + " | " + cache
        + " | " + parallel
        + " | " + autoJdk
        + " | " + shape.text()
        + (jvmArgs == null || jvmArgs.isBlank() ? "" : " | JVM args " + summarizeJvmArgs(jvmArgs));
    return new GradleSummary(wrapperText, shape, text);
  }

  /** Returns the major version, such as 21 for {@code 21.0.4+7} and 8 for {@code 1.8.0}, or {@code ?}. */
  private static String javaFeatureVersion(String version) {
    if (version == null || version.isBlank()) return "?";
    String clean = version.trim();
    if (clean.startsWith("1.")) {
      int next = clean.indexOf('.', 2);
      return next > 0 ? clean.substring(2, next) : clean.substring(2);
    }
    int dot = clean.indexOf('.');
    int dash = clean.indexOf('-');
    int plus = clean.indexOf('+');
    int end = clean.length();
    if (dot > 0) end = Math.min(end, dot);
    if (dash > 0) end = Math.min(end, dash);
    if (plus > 0) end = Math.min(end, plus);
    return clean.substring(0, end);
  }

  /** Returns the first of the two that is a folder, or null. */
  private static File firstExistingDirectory(File first, File second) {
    if (first != null && first.isDirectory()) return first.getAbsoluteFile();
    if (second != null && second.isDirectory()) return second.getAbsoluteFile();
    return null;
  }

  /** Returns a trimmed system property, or the fallback if it is missing or blank. */
  private static String cleanProperty(String key, String fallback) {
    String value = System.getProperty(key, "").trim();
    return value.isBlank() ? fallback : value;
  }

  /** Shortens a path inside the user's home folder to start with {@code ~}. */
  private static String compactHome(String path) {
    String home = System.getProperty("user.home", "").trim();
    if (!home.isBlank() && path.startsWith(home)) return "~" + path.substring(home.length());
    return path;
  }

  /** Returns a value from the folder's {@code gradle.properties}, or null. */
  private static String gradleProperty(File root, String key) {
    return root == null ? null : GradleProperties.read(root.toPath(), key);
  }

  /** Returns true only if the Gradle property is set to true. */
  private static boolean booleanGradleProperty(File root, String key) {
    return Boolean.parseBoolean(String.valueOf(gradleProperty(root, key)));
  }

  /** Returns the Gradle version named in the wrapper's download address, or null. */
  private static String gradleWrapperVersion(File root) {
    if (root == null) return null;
    Path path = root.toPath().resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.properties");
    if (!Files.isRegularFile(path)) return null;
    try {
      for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
        int marker = line.indexOf("gradle-");
        if (marker < 0) continue;
        int start = marker + "gradle-".length();
        int end = line.indexOf('-', start);
        if (end > start) return line.substring(start, end);
      }
    } catch (Exception ignored) {
      return null;
    }
    return null;
  }

  /** Puts JVM arguments on one line of at most 42 characters. */
  private static String summarizeJvmArgs(String value) {
    String normalized = value.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= 42) return normalized;
    return normalized.substring(0, 39) + "...";
  }

  /** The Gradle settings and project size, with the text for the tooltip. */
  private record GradleSummary(String wrapper, ProjectShape shape, String text) {
  }

  /** How many modules, Java files and Gradle files a project has. */
  private record ProjectShape(int modules, int javaFiles, int gradleFiles) {
    /** Counts build and Java files up to five folders deep, stopping at {@link #COUNT_LIMIT} of each. */
    static ProjectShape capture(File root) {
      if (root == null || !root.isDirectory()) return new ProjectShape(0, 0, 0);
      int modules = 0;
      int javaFiles = 0;
      int gradleFiles = 0;
      try (var stream = Files.walk(root.toPath(), 5)) {
        var iterator = stream.iterator();
        while (iterator.hasNext()) {
          Path path = iterator.next();
          Path fileName = path.getFileName();
          if (fileName == null) continue;
          String name = fileName.toString();
          if ("build.gradle.kts".equals(name) || "build.gradle".equals(name)) {
            gradleFiles = Math.min(COUNT_LIMIT, gradleFiles + 1);
            modules = Math.min(COUNT_LIMIT, modules + 1);
          } else if (name.endsWith(".java")) {
            javaFiles = Math.min(COUNT_LIMIT, javaFiles + 1);
          }
          if (modules >= COUNT_LIMIT && javaFiles >= COUNT_LIMIT && gradleFiles >= COUNT_LIMIT) break;
        }
      } catch (Exception ignored) {
        return new ProjectShape(modules, javaFiles, gradleFiles);
      }
      return new ProjectShape(modules, javaFiles, gradleFiles);
    }

    /** Returns the counts as a sentence for the tooltip. */
    String text() {
      if (modules == 0 && javaFiles == 0 && gradleFiles == 0) return "project shape ?";
      return modules + " modules, " + javaFiles + " Java files, " + gradleFiles + " Gradle files";
    }

    /** Returns the short text for the status chip. */
    String chipText() {
      if (modules == 0 && javaFiles == 0 && gradleFiles == 0) return "Project ?";
      return modules + " modules";
    }
  }
}
