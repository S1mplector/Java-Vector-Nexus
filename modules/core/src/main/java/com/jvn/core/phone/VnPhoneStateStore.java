package com.jvn.core.phone;

import java.io.IOException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.vn.VnState;

/**
 * Persists phone state through the existing VN variable map so save/load and
 * rollback inherit the behavior automatically.
 */
public final class VnPhoneStateStore {
  private static final Logger log = LoggerFactory.getLogger(VnPhoneStateStore.class);
  public static final String VAR_PHONE_PROPERTIES = "ui.phone.properties";

  private VnPhoneStateStore() {
  }

  /**
   * Returns the phone data stored in a story's variables or, if there is none or it can't be read, the seed
   * data.
   *
   * @param state the story, or {@code null} to use the seed
   * @param seedSupplier provides the initial data; {@code null} means empty data
   */
  public static VnPhoneData load(VnState state, Supplier<VnPhoneData> seedSupplier) {
    if (state == null) {
      return seedSupplier == null ? new VnPhoneData() : safeSeed(seedSupplier);
    }
    Object raw = state.getVariable(VAR_PHONE_PROPERTIES);
    if (raw instanceof String text && !text.isBlank()) {
      try {
        return VnPhonePropertiesCodec.loadFromString(text);
      } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
      }
    }
    return seedSupplier == null ? new VnPhoneData() : safeSeed(seedSupplier);
  }

  /** Stores phone data in the story's variables. Does nothing if either argument is {@code null}. */
  public static void save(VnState state, VnPhoneData data) {
    if (state == null || data == null) return;
    state.setVariable(VAR_PHONE_PROPERTIES, VnPhonePropertiesCodec.toPropertiesString(data));
  }

  private static VnPhoneData safeSeed(Supplier<VnPhoneData> seedSupplier) {
    try {
      VnPhoneData data = seedSupplier.get();
      return data == null ? new VnPhoneData() : data;
    } catch (Exception e) {
      log.warn("The phone's starting content could not be read, so the phone is empty", e);
      return new VnPhoneData();
    }
  }
}
