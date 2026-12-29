package com.jvn.core.vn;

/**
 * A command that the story doesn't carry out itself but passes on to a {@link VnInterop}. This is how scripts
 * change variables, play timelines, open JES scenes or call Java code.
 *
 * <p>The provider decides who handles the command. The payload is the rest of the command as text, and only the
 * provider knows its format; many split it with {@link VnArgTokenizer}. Instances don't change.
 */
public class VnExternalCommand {
  private final String provider; // e.g., "jes", "java", "custom"
  private final String payload;  // free-form arg string, provider-specific

  /**
   * Creates a command. {@code null} counts as empty.
   *
   * @param provider who handles it, such as {@code jes} or {@code java}
   * @param payload its arguments, in a format that the provider defines
   */
  public VnExternalCommand(String provider, String payload) {
    this.provider = provider == null ? "" : provider;
    this.payload = payload == null ? "" : payload;
  }

  /** Returns who handles the command; empty if it wasn't given. */
  public String getProvider() { return provider; }
  /** Returns the arguments as one text; empty if there are none. */
  public String getPayload() { return payload; }
}
