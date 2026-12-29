package com.jvn.editor.vcs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.editor.vcs.LinuxSecretServiceBackend.LibSecret;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Handling of the memory that libsecret returns. It runs on every system, because it needs no real library. */
class LinuxSecretServiceMemoryTest {
  /** The library must get its own address back. A copy would leave the token in memory and could crash. */
  @Test
  void releasesTheAddressThatTheLibraryReturned() {
    List<Object> released = new ArrayList<>();
    LibSecret library = (LibSecret) Proxy.newProxyInstance(LibSecret.class.getClassLoader(),
        new Class<?>[] {LibSecret.class}, (proxy, method, arguments) -> {
          assertEquals("secret_password_free", method.getName());
          released.add(arguments[0]);
          return null;
        });
    try (Memory memory = new Memory(32)) {
      memory.setString(0, "ghp_example");
      Pointer password = memory;

      assertEquals("ghp_example", LinuxSecretServiceBackend.takePassword(library, password));
      assertEquals(List.of(password), released);
    }
  }
}
