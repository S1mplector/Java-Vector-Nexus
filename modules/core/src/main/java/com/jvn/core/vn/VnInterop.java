package com.jvn.core.vn;

/**
 * Carries out the commands of a story that go beyond showing text and pictures. {@link DefaultVnInterop}
 * handles those that only need the story's state. The game's runtime adds others, such as opening JES scenes,
 * and custom games can add their own.
 */
public interface VnInterop {
  /**
   * Carries out a command. This runs on the thread that updates the story, so it must not take long. An
   * exception is shown to the player as an error, and the story goes on with the next step.
   *
   * <p>Commands are also passed on while the story jumps to a later position and only prepares its state. At
   * that time, only providers that change the state are called.
   *
   * @param command the command to carry out
   * @param scene the story that issued it
   * @return how the story continues; {@code null} means {@link VnInteropResult#advance()}
   */
  VnInteropResult handle(VnExternalCommand command, VnScene scene);
}
