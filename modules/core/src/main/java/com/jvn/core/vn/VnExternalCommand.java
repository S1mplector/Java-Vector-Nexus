package com.jvn.core.vn;

/** A command that the story passes on to a {@link VnInterop}. */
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

  public String getProvider() { return provider; }
  public String getPayload() { return payload; }
}
