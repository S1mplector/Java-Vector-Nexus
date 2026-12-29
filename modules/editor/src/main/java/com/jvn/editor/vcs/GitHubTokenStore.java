package com.jvn.editor.vcs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * Stores the GitHub token in the system's own store for passwords, or in an encrypted file if there is none. A
 * token that an older version has saved in the file is moved to the system's store when it is loaded for the
 * first time.
 *
 * <p>The choice is made at the first use and stays for the life of the object.
 */
public final class GitHubTokenStore {

  /**
   * Where to store the token. {@code AUTO} takes the system's store if it works and the file otherwise. The
   * other two only allow one place, and {@code OS_KEYSTORE} needs a computer with such a store.
   */
  public enum StorageBackend { AUTO, OS_KEYSTORE, AES_FILE }

  private final Path legacyTokenFile;
  private final Path legacyKeyFile;
  private final StorageBackend requestedBackend;

  /** The place that was chosen, or {@code null} before the first use. */
  private CredentialBackend resolvedBackend;
  private boolean downgradedToFileBackend;

  /** Uses the system's store, or the usual file in the user's folder. */
  public GitHubTokenStore() {
    this(AesFileBackend.defaultTokenFilePath(), AesFileBackend.defaultKeyFilePath(), StorageBackend.AUTO);
  }

  /**
   * Uses the given place, with the usual file in the user's folder.
   *
   * @param backend where to store the token. With {@code OS_KEYSTORE} on a computer without a system store,
   *     reading, saving and deleting a token fail with a {@link NullPointerException}.
   */
  public GitHubTokenStore(StorageBackend backend) {
    this(AesFileBackend.defaultTokenFilePath(), AesFileBackend.defaultKeyFilePath(), backend);
  }

  /** Uses the given files if the token has to be stored in a file. */
  public GitHubTokenStore(Path tokenFile, Path keyFile, StorageBackend backend) {
    this.legacyTokenFile = tokenFile;
    this.legacyKeyFile = keyFile;
    this.requestedBackend = backend;
  }

  /** Test-only seam: forces a specific fake {@link CredentialBackend} in place of OS resolution. */
  static GitHubTokenStore forTesting(Path tokenFile, Path keyFile, CredentialBackend fakeOsBackend) {
    GitHubTokenStore store = new GitHubTokenStore(tokenFile, keyFile, StorageBackend.OS_KEYSTORE);
    store.resolvedBackend = fakeOsBackend;
    return store;
  }

  /** Returns whether there is a token in the chosen place or in the file. */
  public boolean hasToken() {
    CredentialBackend backend = resolveBackend();
    if (backend.exists()) return true;
    return legacyFileBackend().exists();
  }

  /**
   * Saves the token in the chosen place.
   *
   * @throws IOException if it can't be saved
   * @throws IllegalArgumentException if it is blank
   */
  public void saveToken(String token) throws IOException {
    CredentialBackend backend = resolveBackend();
    backend.save(token);
  }

  /**
   * Returns the token and moves it from the file to the chosen place if necessary. If the system's store can't
   * be read, the token in the file is used.
   */
  public Optional<String> loadToken() {
    CredentialBackend backend = resolveBackend();
    AesFileBackend legacy = legacyFileBackend();

    if (!backend.exists()) {
      return migrateFromLegacyIfPresent(backend, legacy);
    }

    try {
      Optional<String> loaded = backend.load();
      if (loaded.isPresent()) return loaded;
      return migrateFromLegacyIfPresent(backend, legacy);
    } catch (IOException ex) {
      Optional<String> legacyToken = legacy.load();
      if (legacyToken.isPresent()) return legacyToken;
      return Optional.empty();
    }
  }

  /**
   * Deletes the token in the chosen place and in the file.
   *
   * @throws IOException if it can't be deleted
   */
  public void clearToken() throws IOException {
    CredentialBackend backend = resolveBackend();
    backend.clear();
    legacyFileBackend().clear();
  }

  /** Moves the token from the file to the chosen place. If that fails, it is returned and stays in the file. */
  private Optional<String> migrateFromLegacyIfPresent(CredentialBackend backend, AesFileBackend legacy) {
    Optional<String> legacyToken = legacy.load();
    if (legacyToken.isEmpty()) return Optional.empty();
    try {
      backend.save(legacyToken.get());
      legacy.clear();
    } catch (IOException ex) {
      // Migration write failed; still return the legacy token this once rather than losing it.
      return legacyToken;
    }
    return legacyToken;
  }

  /** Returns the file as a place for the token. */
  private AesFileBackend legacyFileBackend() {
    return new AesFileBackend(legacyTokenFile, legacyKeyFile);
  }

  /** Returns the place for the token and chooses it at the first call. */
  private CredentialBackend resolveBackend() {
    if (resolvedBackend != null) return resolvedBackend;

    if (requestedBackend == StorageBackend.AES_FILE) {
      resolvedBackend = legacyFileBackend();
      return resolvedBackend;
    }

    if (requestedBackend == StorageBackend.OS_KEYSTORE) {
      resolvedBackend = osNativeBackendForCurrentPlatform();
      return resolvedBackend;
    }

    // AUTO
    if (downgradedToFileBackend) {
      resolvedBackend = legacyFileBackend();
      return resolvedBackend;
    }

    try {
      CredentialBackend native_ = osNativeBackendForCurrentPlatform();
      if (native_ == null) {
        downgradedToFileBackend = true;
        resolvedBackend = legacyFileBackend();
      } else {
        // Constructing the backend object alone cannot surface a JNA native-library-load
        // failure: for WindowsDpapiBackend/MacKeychainBackend, Native.load(...) runs inside
        // the static initializer of a nested interface (CredAdvapi32 / CoreFoundation &
        // Security), which only executes on first reference to that interface's INSTANCE
        // field — i.e. on the first real method call, not at `new ...Backend()` time. So a
        // cheap probe call is required here to actually trigger (and catch) that failure
        // during resolution, consistent with LinuxSecretServiceBackend's own explicit
        // isAvailable() probe, which already does this for libsecret. exists() is the
        // cheapest read-only, side-effect-free method every backend implements for this.
        native_.exists();
        resolvedBackend = native_;
      }
    } catch (RuntimeException | LinkageError ex) {
      downgradedToFileBackend = true;
      resolvedBackend = legacyFileBackend();
    }
    return resolvedBackend;
  }

  /** Returns the store of this system, or {@code null} if there is none. */
  private CredentialBackend osNativeBackendForCurrentPlatform() {
    String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    if (os.contains("win")) return new WindowsDpapiBackend();
    if (os.contains("mac")) return new MacKeychainBackend();
    if (os.contains("nux") || os.contains("nix")) {
      LinuxSecretServiceBackend linux = new LinuxSecretServiceBackend();
      return linux.isAvailable() ? linux : null;
    }
    return null;
  }
}
