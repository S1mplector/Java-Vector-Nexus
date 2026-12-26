package com.jvn.editor;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import javax.tools.ToolProvider;

/** The Java, Gradle and project facts shown beside the editor's performance figures. */
record PerfEnvironment(
    String javaText,
    String gradleText,
    String javaChip,
    String jdkChip,
    String gradleChip,
    String projectShapeChip) {
  private static final int COUNT_LIMIT = 999;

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

  private static String javaRuntimeSummary(File root, String runtime, String toolchain, String compiler) {
    String vendor = cleanProperty("java.vendor", "unknown vendor");
    String vm = cleanProperty("java.vm.name", "VM");
    String home = cleanProperty("java.home", "");
    String target = toolchain == null || toolchain.isBlank() ? "" : " target " + toolchain;
    return "Java " + runtime + target + " | " + compiler + " | " + vendor + " " + vm
        + (home.isBlank() ? "" : " | " + compactHome(home));
  }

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

  private static File firstExistingDirectory(File first, File second) {
    if (first != null && first.isDirectory()) return first.getAbsoluteFile();
    if (second != null && second.isDirectory()) return second.getAbsoluteFile();
    return null;
  }

  private static String cleanProperty(String key, String fallback) {
    String value = System.getProperty(key, "").trim();
    return value.isBlank() ? fallback : value;
  }

  private static String compactHome(String path) {
    String home = System.getProperty("user.home", "").trim();
    if (!home.isBlank() && path.startsWith(home)) return "~" + path.substring(home.length());
    return path;
  }

  private static String gradleProperty(File root, String key) {
    if (root == null || key == null || key.isBlank()) return null;
    Path path = root.toPath().resolve("gradle.properties");
    if (!Files.isRegularFile(path)) return null;
    try (InputStream in = Files.newInputStream(path)) {
      Properties props = new Properties();
      props.load(in);
      String value = props.getProperty(key);
      return value == null ? null : value.trim();
    } catch (Exception ignored) {
      return null;
    }
  }

  private static boolean booleanGradleProperty(File root, String key) {
    return Boolean.parseBoolean(String.valueOf(gradleProperty(root, key)));
  }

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

  private static String summarizeJvmArgs(String value) {
    String normalized = value.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= 42) return normalized;
    return normalized.substring(0, 39) + "...";
  }

  private record GradleSummary(String wrapper, ProjectShape shape, String text) {
  }

  private record ProjectShape(int modules, int javaFiles, int gradleFiles) {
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

    String text() {
      if (modules == 0 && javaFiles == 0 && gradleFiles == 0) return "project shape ?";
      return modules + " modules, " + javaFiles + " Java files, " + gradleFiles + " Gradle files";
    }

    String chipText() {
      if (modules == 0 && javaFiles == 0 && gradleFiles == 0) return "Project ?";
      return modules + " modules";
    }
  }
}
