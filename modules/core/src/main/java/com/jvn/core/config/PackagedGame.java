package com.jvn.core.config;

/**
 * Tells whether the running game was packaged for players or is being worked on.
 *
 * <p>Launchers of packaged games set the system property {@value #PROPERTY} to {@code true}: the scripts of portable and
 * bundled packages on the command line, and {@code GamePackageLauncher} for native ones. Games started by the editor, the
 * Engine Hub or Gradle don't have it, so aids for developers stay available there.
 *
 * <p>This is no protection. Players can change how their copy is started, so only use it for what would get in their way.
 */
public final class PackagedGame {
  /** Name of the system property. The launch scripts in {@code build.gradle.kts} contain it as well. */
  public static final String PROPERTY = "jvn.packaged";

  private PackagedGame() {}

  /** Marks the running game as packaged. Call this before the game window is created. */
  public static void mark() {
    System.setProperty(PROPERTY, "true");
  }

  /** Returns whether the game was started from a package. Anything but {@code true} in the property means no. */
  public static boolean isRunning() {
    return Boolean.getBoolean(PROPERTY);
  }
}
