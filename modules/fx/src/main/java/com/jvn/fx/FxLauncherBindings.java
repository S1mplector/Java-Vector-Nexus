package com.jvn.fx;

import com.jvn.core.input.ActionBindingProfile;
import com.jvn.core.input.ActionBindingProfileStore;
import com.jvn.core.input.ActionMap;
import com.jvn.core.input.InputActions;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnSettingsStore;
import java.util.HashSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds out which keys and buttons trigger which action in a running game.
 *
 * <p>The player's key bindings can be in two places: as text inside the settings, or in a profile file that the
 * settings point to. {@link FxLauncher} gets a finished {@link com.jvn.core.input.ActionMap} from here and
 * doesn't need to know where it came from.
 */
final class FxLauncherBindings {
  private static final Logger log = LoggerFactory.getLogger(FxLauncherBindings.class);
  private FxLauncherBindings() {}

  /** Loads the bindings of the player's saved settings. */
  static ActionMap load() {
    return load(new VnSettingsStore().load());
  }

  /**
   * Loads the bindings that belong to these settings.
   *
   * <p>A profile written into the settings comes first, then the profile file. If the file can't be read, the
   * engine's default bindings are used and a warning is logged.
   *
   * <p>Profiles that have no row for rolling the story back or forward get the defaults for these two. A row
   * without any keys is kept, because it means that the player removed them on purpose.
   *
   * @param settings settings to read; not {@code null}
   */
  static ActionMap load(VnSettings settings) {
    ActionBindingProfile profile;
    if (settings.getInputProfileSerialized() != null && !settings.getInputProfileSerialized().isBlank()) {
      profile = ActionBindingProfile.deserialize(settings.getInputProfileSerialized());
    } else {
      profile = InputActions.defaultProfile();
      try {
        ActionBindingProfileStore store = new ActionBindingProfileStore(settings.getInputProfilePath());
        // if a saved profile exists, prefer it
        profile = store.load();
      } catch (Exception e) {
        log.warn("Could not read key bindings; using defaults", e);
      }
    }
    // Explicit rollback and rollforward rows override their defaults, even when empty.
    profile.bindings().computeIfAbsent(InputActions.ROLLBACK,
        key -> new HashSet<>(InputActions.defaultProfile().bindings().get(key)));
    profile.bindings().computeIfAbsent(InputActions.ROLLFORWARD,
        key -> new HashSet<>(InputActions.defaultProfile().bindings().get(key)));
    ActionMap map = new ActionMap(new com.jvn.core.input.Input());
    map.loadProfile(profile);
    return map;
  }
}
