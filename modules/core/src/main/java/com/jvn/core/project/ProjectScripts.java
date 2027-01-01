package com.jvn.core.project;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

/**
 * Finds the scripts of a project on disk, for tools that parse a script without running the game. They must find
 * the same files as {@link com.jvn.core.vn.VnScenarioLoader}, or a script works in one place and fails in the other.
 */
public final class ProjectScripts {
  private static final String SCRIPTS_FOLDER = "scripts";

  private ProjectScripts() {}

  /**
   * Opens a file that a script includes. Use it as the parser's include resolver: the parser has already added the
   * folder of the including script to the path, so it must not be added again here.
   *
   * @param projectRoot the project's folder; without one nothing can be found
   * @param includePath path from the parser, relative to the scripts folder or the project
   * @return the open file, which the caller must close
   * @throws IOException if the file is missing, outside the project or can't be read
   */
  public static InputStream openInclude(File projectRoot, String includePath) throws IOException {
    return Files.newInputStream(resolveInclude(projectRoot, includePath));
  }

  /** Also used to map diagnostics back to the exact file read by the parser. */
  public static Path resolveInclude(File projectRoot, String includePath) throws IOException {
    if (projectRoot == null) throw new IOException("Project root not available for include: " + includePath);
    String path = includePath == null ? "" : includePath.trim().replace('\\', '/').replaceFirst("^/+", "");
    if (path.isEmpty()) throw new IOException("Include path is empty");

    Path root = normalized(projectRoot);
    // The order in which the game looks.
    for (String folder : List.of("game/scripts", SCRIPTS_FOLDER, "")) {
      Path file = resolve(root.resolve(folder), path, includePath);
      if (file.startsWith(root) && Files.isRegularFile(file)) return file;
    }
    throw new IOException("Included script not found: " + includePath);
  }

  /**
   * Returns the project that a script belongs to.
   *
   * @param projectRoot the open project; returned as it is unless it is {@code null}
   * @param script may be {@code null}
   * @return the project, else the folder that contains the script's {@code scripts} folder, else the script's own
   *     folder; {@code null} if there is no script either
   */
  public static File rootFor(File projectRoot, File script) {
    if (projectRoot != null) return projectRoot;
    File inferred = inferRoot(script);
    if (inferred != null) return inferred;
    return script == null ? null : script.getAbsoluteFile().getParentFile();
  }

  /** Returns the folder that contains the closest {@code scripts} folder around a script, or {@code null}. */
  public static File inferRoot(File script) {
    if (script == null) return null;
    for (Path folder = normalized(script).getParent(); folder != null; folder = folder.getParent()) {
      Path name = folder.getFileName();
      if (name != null && SCRIPTS_FOLDER.equalsIgnoreCase(name.toString())) {
        return (folder.getParent() == null ? folder : folder.getParent()).toFile();
      }
    }
    return null;
  }

  /**
   * Returns the name by which the game knows a script, which its includes are relative to.
   *
   * @param projectRoot may be {@code null}
   * @return the path with {@code /} from the scripts folder, else from the project, else only the file name
   */
  public static String nameOf(File projectRoot, File script) {
    if (projectRoot == null) return script.getName();
    Path file = normalized(script);
    Path root = normalized(projectRoot);
    for (Path folder : List.of(root.resolve(SCRIPTS_FOLDER), root)) {
      if (file.startsWith(folder)) return folder.relativize(file).toString().replace('\\', '/');
    }
    return script.getName();
  }

  /**
   * Resolves a path in a folder.
   *
   * @throws IOException if the path contains characters that aren't allowed
   */
  private static Path resolve(Path folder, String path, String includePath) throws IOException {
    try {
      return folder.resolve(path).normalize();
    } catch (InvalidPathException invalid) {
      throw new IOException("Include path is not valid: " + includePath, invalid);
    }
  }

  /** Returns the absolute path without {@code .} and {@code ..} parts. */
  private static Path normalized(File file) {
    return file.toPath().toAbsolutePath().normalize();
  }
}
