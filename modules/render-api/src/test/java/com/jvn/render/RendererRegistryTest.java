package com.jvn.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.scene2d.Blitter2D;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests for {@link RendererRegistry}. */
class RendererRegistryTest {
  @TempDir Path services;

  @Test
  void findsEveryRegisteredFactoryByName() throws Exception {
    RendererRegistry registry = registryWith(FirstFactory.class, SecondFactory.class);

    assertEquals(Set.of("First", "Second"), Set.copyOf(registry.getAvailableRenderers()));
    assertEquals(2, registry.getAvailableRenderers().size());
    assertTrue(registry.isAvailable("Second"));
    assertInstanceOf(SecondFactory.class, registry.get("Second"));
    assertInstanceOf(FirstFactory.class, registry.get("First"));
    assertFalse(registry.isAvailable("Missing"));
    assertNull(registry.get("Missing"));
  }

  @Test
  void getFirstReturnsARegisteredFactory() throws Exception {
    assertInstanceOf(FirstFactory.class, registryWith(FirstFactory.class).getFirst());
  }

  @Test
  void isEmptyWithoutFactories() throws Exception {
    RendererRegistry registry = registryWith();

    assertTrue(registry.getAvailableRenderers().isEmpty());
    assertNull(registry.getFirst());
  }

  /** Lists the factories in a service file that only this registry can see. */
  private RendererRegistry registryWith(Class<?>... factories) throws Exception {
    Path file = services.resolve("META-INF/services/" + RendererFactory.class.getName());
    Files.createDirectories(file.getParent());
    Files.write(file, java.util.Arrays.stream(factories).map(Class::getName).toList());
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    try (URLClassLoader loader =
        new URLClassLoader(new URL[] {services.toUri().toURL()}, getClass().getClassLoader())) {
      thread.setContextClassLoader(loader);
      return new RendererRegistry();
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  public static class FirstFactory implements RendererFactory {
    @Override public Blitter2D createBlitter2D(RenderSurface surface) {
      throw new UnsupportedOperationException();
    }

    @Override public String getRendererName() {
      return "First";
    }
  }

  public static class SecondFactory extends FirstFactory {
    @Override public String getRendererName() {
      return "Second";
    }
  }
}
