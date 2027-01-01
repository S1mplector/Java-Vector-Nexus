package com.jvn.core.vn.save;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decides which Java types may be loaded from a save file.
 *
 * <p>Loading a Java object can run code belonging to its type, and players share save files, so only
 * engine save data, plain values and collections are accepted by default. A game that stores its own
 * objects with {@code VnState.setRpgState} must register them with {@link #allow} at startup.</p>
 */
public final class VnSaveTypes {
  /** Packages whose types are accepted. Packages below them don't count. */
  private static final Set<String> PACKAGES = Set.of(
      "com.jvn.core.rpg", "java.math", "java.time", "java.util",
      "java.util.concurrent", "java.util.concurrent.atomic", "java.util.concurrent.locks");
  /** Single types that are accepted besides those of {@link #PACKAGES}. */
  private static final Set<String> TYPES = Set.of(
      VnSaveData.class.getName(), VnSaveData.SettingsData.class.getName(), VnSaveData.OverlayRef.class.getName(),
      "java.lang.Object", "java.lang.String", "java.lang.String$CaseInsensitiveComparator",
      "java.lang.Boolean", "java.lang.Character", "java.lang.Number", "java.lang.Byte",
      "java.lang.Short", "java.lang.Integer", "java.lang.Long", "java.lang.Float",
      "java.lang.Double", "java.lang.Enum", "java.lang.Record");
  /** Names of the types that games registered. Safe to use from several threads. */
  private static final Set<String> REGISTERED = ConcurrentHashMap.newKeySet();

  private VnSaveTypes() {}

  /** Lets saves contain these game types, together with any types nested inside them. */
  public static void allow(Class<?>... types) {
    for (Class<?> type : types) REGISTERED.add(type.getName());
  }

  /**
   * Reads the first object of a save.
   *
   * @throws BlockedTypeException if the save contains a type that isn't allowed
   */
  static Object read(byte[] bytes) throws IOException, ClassNotFoundException {
    return read(new ByteArrayInputStream(bytes));
  }

  /**
   * Reads the first object of a save and closes the stream.
   *
   * @param source start of the serialized data
   * @throws BlockedTypeException if the save contains a type that isn't allowed
   */
  static Object read(InputStream source) throws IOException, ClassNotFoundException {
    try (ObjectInputStream input = new RestrictedInput(source)) {
      return input.readObject();
    }
  }

  /**
   * Returns whether a type may be loaded. Arrays are allowed if their elements are.
   *
   * @param streamName class name as in serialized data, where arrays start with {@code [}
   */
  private static boolean isAllowed(String streamName) {
    String name = streamName;
    if (name.startsWith("[")) {
      name = name.substring(name.lastIndexOf('[') + 1);
      if (name.length() == 1) return true; // array of primitive values
      name = name.substring(1, name.length() - 1);
    }
    if (TYPES.contains(name)) return true;
    int dot = name.lastIndexOf('.');
    if (dot > 0 && PACKAGES.contains(name.substring(0, dot))) return true;
    for (String registered : REGISTERED) {
      if (name.equals(registered) || name.startsWith(registered + "$")) return true;
    }
    return false;
  }

  /** Reports a type that is not on the list, before any of its code can run. */
  static final class BlockedTypeException extends InvalidClassException {
    private static final long serialVersionUID = 1L;

    /** Creates the exception with a hint for the game's author. */
    BlockedTypeException(String type) {
      super(type, "This type is not allowed in save files. If it belongs to the game, "
          + "register it with VnSaveTypes.allow at startup");
    }
  }

  // Checks names instead of using ObjectInputFilter, which is not available on Android.
  /**
   * Reads objects and refuses types that aren't allowed when their name appears in the data, before the class
   * is loaded.
   */
  private static final class RestrictedInput extends ObjectInputStream {
    /** Starts reading serialized data. */
    RestrictedInput(InputStream source) throws IOException {
      super(source);
    }

    @Override
    protected Class<?> resolveClass(ObjectStreamClass description) throws IOException, ClassNotFoundException {
      if (!isAllowed(description.getName())) throw new BlockedTypeException(description.getName());
      return super.resolveClass(description);
    }

    @Override
    protected Class<?> resolveProxyClass(String[] interfaces) throws IOException {
      throw new BlockedTypeException("proxy of " + String.join(", ", interfaces));
    }
  }
}
