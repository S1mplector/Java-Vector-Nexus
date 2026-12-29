package com.jvn.editor.vcs;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Stores the GitHub token in a file that is encrypted with AES. The key is created on this computer and is in a
 * second file. Both can only be read by their owner where the system supports it. Anyone who can read both
 * files can read the token, so this is weaker than the system's own store.
 *
 * <p>{@link GitHubTokenStore} uses it if the system's store isn't available, and to take over tokens that older
 * versions have saved here.
 */
final class AesFileBackend implements CredentialBackend {
  private static final String AES = "AES";
  private static final String CIPHER_TRANSFORM = "AES/GCM/NoPadding";
  private static final int GCM_TAG_BITS = 128;
  /** Length of the random start value in bytes. It is stored before the encrypted text. */
  private static final int GCM_IV_BYTES = 12;
  private static final int AES_KEY_BITS = 256;

  private final Path tokenFile;
  private final Path keyFile;

  /** Uses the given files. They don't have to exist. */
  AesFileBackend(Path tokenFile, Path keyFile) {
    this.tokenFile = tokenFile;
    this.keyFile = keyFile;
  }

  /** Returns the usual file for the token. */
  static Path defaultTokenFilePath() {
    return Path.of(System.getProperty("user.home", "."), ".jvn-editor", "github-token.enc");
  }

  /** Returns the usual file for the key. */
  static Path defaultKeyFilePath() {
    return Path.of(System.getProperty("user.home", "."), ".jvn-editor", ".github-key");
  }

  @Override
  public boolean exists() {
    return Files.isRegularFile(tokenFile) && Files.isRegularFile(keyFile);
  }

  /**
   * Encrypts and saves the token, without spaces around it. The key is created if necessary.
   *
   * @throws IllegalArgumentException if the token is blank
   */
  @Override
  public void save(String token) throws IOException {
    if (token == null || token.isBlank()) throw new IllegalArgumentException("Token cannot be empty.");
    Path parent = tokenFile.getParent();
    if (parent != null) Files.createDirectories(parent);

    try {
      SecretKey key = loadOrCreateKey();
      Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
      byte[] iv = new byte[GCM_IV_BYTES];
      new SecureRandom().nextBytes(iv);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
      byte[] ciphertext = cipher.doFinal(token.trim().getBytes(StandardCharsets.UTF_8));

      ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
      buffer.put(iv).put(ciphertext);
      Files.write(tokenFile, buffer.array());
      lockDownToOwner(tokenFile);
    } catch (GeneralSecurityException ex) {
      throw new IOException("Failed to encrypt GitHub token.", ex);
    }
  }

  /** Returns the token, or nothing if a file is missing, damaged or was encrypted with another key. */
  @Override
  public Optional<String> load() {
    if (!exists()) return Optional.empty();
    try {
      byte[] keyBytes = Files.readAllBytes(keyFile);
      byte[] payload = Files.readAllBytes(tokenFile);
      if (keyBytes.length == 0 || payload.length <= GCM_IV_BYTES) return Optional.empty();

      SecretKey key = new SecretKeySpec(keyBytes, AES);
      byte[] iv = new byte[GCM_IV_BYTES];
      ByteBuffer buffer = ByteBuffer.wrap(payload);
      buffer.get(iv);
      byte[] ciphertext = new byte[buffer.remaining()];
      buffer.get(ciphertext);

      Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
      byte[] plaintext = cipher.doFinal(ciphertext);
      return Optional.of(new String(plaintext, StandardCharsets.UTF_8));
    } catch (IOException | GeneralSecurityException ex) {
      return Optional.empty();
    }
  }

  /** Deletes the token and its key. */
  @Override
  public void clear() throws IOException {
    Files.deleteIfExists(tokenFile);
    Files.deleteIfExists(keyFile);
  }

  /** Returns the saved key, or creates and saves a new one if it is missing or has the wrong length. */
  private SecretKey loadOrCreateKey() throws IOException, GeneralSecurityException {
    if (Files.isRegularFile(keyFile)) {
      byte[] existing = Files.readAllBytes(keyFile);
      if (existing.length == AES_KEY_BITS / 8) {
        return new SecretKeySpec(existing, AES);
      }
    }
    KeyGenerator generator = KeyGenerator.getInstance(AES);
    generator.init(AES_KEY_BITS);
    SecretKey key = generator.generateKey();
    Path parent = keyFile.getParent();
    if (parent != null) Files.createDirectories(parent);
    Files.write(keyFile, key.getEncoded());
    lockDownToOwner(keyFile);
    return key;
  }

  /** Lets only the owner access a file. If the system refuses, the file stays as it is. */
  private void lockDownToOwner(Path path) {
    try {
      if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
        Files.setPosixFilePermissions(path, Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE));
        return;
      }
      AclFileAttributeView aclView = Files.getFileAttributeView(path, AclFileAttributeView.class);
      if (aclView == null) return;
      UserPrincipal owner = aclView.getOwner();
      AclEntry ownerFullControl = AclEntry.newBuilder()
          .setType(AclEntryType.ALLOW)
          .setPrincipal(owner)
          .setPermissions(AclEntryPermission.values())
          .build();
      aclView.setAcl(List.of(ownerFullControl));
    } catch (IOException | UnsupportedOperationException ignored) {
      // Best-effort lockdown; the file remains encrypted even if permission tightening fails.
    }
  }
}
