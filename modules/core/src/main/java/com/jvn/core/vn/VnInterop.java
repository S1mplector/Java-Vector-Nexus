package com.jvn.core.vn;

/** Carries out the external commands of a story. */
public interface VnInterop {
  /**
   * Carries out a command on the thread that runs the story. An exception is shown to the player as an error,
   * and the story goes on.
   *
   * @param scene the story that issued the command
   * @return how the story continues; {@code null} means {@link VnInteropResult#advance()}
   */
  VnInteropResult handle(VnExternalCommand command, VnScene scene);
}
