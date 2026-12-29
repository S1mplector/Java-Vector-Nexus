package com.jvn.core.phone;

import java.io.IOException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.vn.VnState;

/**
 * Keeps the phone's data in a story's variables, as one text in the format of {@link VnPhonePropertiesCodec}.
 * Saving, loading and going back in the story then restore the phone too, without any code of their own.
 */
public final class VnPhoneStateStore {
  private static final Logger log = LoggerFactory.getLogger(VnPhoneStateStore.class);
  /** Name of the story variable with the phone's data. */
  public static final String VAR_PHONE_PROPERTIES = "ui.phone.properties";

  private VnPhoneStateStore() {
  }

  /**
   * Returns the phone data stored in a story's variables or, if there is none, the seed data. Data that can't
   * be read is replaced by the seed data too, without a message in the log.
   *
   * <p>Each call returns a new object, so changes need {@link #save}.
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

  /** Returns the initial data, or empty data if the supplier returns {@code null} or fails. A failure is logged. */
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
