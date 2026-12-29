package com.jvn.editor.vcs;

import java.io.IOException;
import java.util.Optional;

/**
 * A place where the GitHub token can be stored: the system's own store for passwords, or an encrypted file.
 * {@link GitHubTokenStore} chooses one.
 */
public interface CredentialBackend {
  /**
   * Returns the token, or nothing if none is stored.
   *
   * @throws IOException if the store can't be read
   */
  Optional<String> load() throws IOException;

  /**
   * Saves the token and replaces an older one.
   *
   * @throws IOException if it can't be saved
   */
  void save(String token) throws IOException;

  /**
   * Deletes the token. It isn't an error if there is none.
   *
   * @throws IOException if it can't be deleted
   */
  void clear() throws IOException;

  /** Returns whether a token is stored. */
  boolean exists();
}
