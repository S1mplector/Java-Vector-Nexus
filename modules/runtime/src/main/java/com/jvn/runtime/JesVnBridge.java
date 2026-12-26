package com.jvn.runtime;

import java.util.HashMap;
import java.util.Map;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioLoader;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.VnEntryScriptResolver;
import com.jvn.scripting.jes.runtime.JesScene2D;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridges JES scenes to VNS scenes: allows JES to start VN segments and resumes on exit.
 */
public class JesVnBridge {
  private static final Logger log = LoggerFactory.getLogger(JesVnBridge.class);
  private static final String DEFAULT_ENTRY_SCRIPT = "story/prologue.vns";
  private final Engine engine;
  private final VnScenarioLoader scenarioLoader = new VnScenarioLoader();

  private final AudioFacade audio;
  private final VnSettings settings;

  /** Creates a bridge that uses the audio of the story below the scene and default settings. */
  public JesVnBridge(Engine engine) {
    this(engine, null, null);
  }

  /**
   * @param audio audio for the scene and the stories it starts, or null to use that of the story below the scene
   * @param settings settings for stories started while there is no story below the scene, or null for the defaults
   */
  public JesVnBridge(Engine engine, AudioFacade audio, VnSettings settings) {
    this.engine = engine;
    this.audio = audio;
    this.settings = settings;
  }

  /**
   * Lets a scene start stories with the calls {@code startVns}, {@code startVn} and {@code vns}, and connects
   * its timelines to the game's audio. {@code null} is ignored.
   */
  public void attach(JesScene2D jes) {
    if (jes == null) return;
    AudioFacade sceneAudio = currentAudio();
    if (sceneAudio != null) jes.setAudioHandler(new JesTimelineAudio(sceneAudio));
    jes.registerCall("startVns", props -> startVns(jes, props));
    jes.registerCall("startVn", props -> startVns(jes, props));
    jes.registerCall("vns", props -> startVns(jes, props));
  }

  private void startVns(JesScene2D jes, Map<String,Object> props) {
    if (jes == null) return;
    String script = str(props, "script", str(props, "name", defaultScriptName()));
    String label = str(props, "label", null);
    boolean replace = bool(props, "replace", false);
    // A replacement has no JES scene beneath it to return to, so it stays unless asked otherwise.
    boolean popOnExit = bool(props, "popOnExit", !replace);
    try {
      VnScene vn = loadVnScene(script, currentVn());
      if (vn == null) return;
      if (label != null && !label.isBlank()) {
        vn.getState().jumpToLabel(label);
      }
      jes.setPaused(true);
      if (vn instanceof BridgedVnScene b) {
        b.setOnExit(() -> {
          jes.setPaused(false);
          Map<String,Object> ev = new HashMap<>();
          ev.put("script", script);
          if (label != null) ev.put("label", label);
          jes.invokeCall("vnsEnded", ev);
        });
        if (popOnExit) {
          b.setOnFinished(() -> {
            if (engine.scenes().peek() == b) engine.scenes().pop();
          });
        }
      }
      if (replace) {
        engine.scenes().replace(vn);
      } else {
        engine.scenes().push(vn);
      }
    } catch (Exception e) {
      log.error("Could not start VN script {} from a JES scene", script, e);
      jes.setPaused(false);
    }
  }

  private VnScene loadVnScene(String script, VnScene current) throws Exception {
    if (script == null || script.isBlank()) return null;
    VnScenario sc = scenarioLoader.load(script);
    BridgedVnScene vn = new BridgedVnScene(sc);
    vn.getState().setSourceScriptName(script);
    vn.setInterop(new RuntimeVnInterop(engine));
    VnSettings from = current != null ? current.getState().getSettings() : settings;
    if (from != null) vn.getState().getSettings().copyFrom(from);
    AudioFacade sceneAudio = currentAudio();
    if (sceneAudio != null) vn.setAudioFacade(sceneAudio);
    return vn;
  }

  /** The story closest to the top. The JES scene itself is usually above it. */
  private VnScene currentVn() {
    if (engine == null || engine.scenes() == null) return null;
    return engine.scenes().findTopmost(VnScene.class);
  }

  private AudioFacade currentAudio() {
    if (audio != null) return audio;
    VnScene current = currentVn();
    return current == null ? null : current.getAudioFacade();
  }

  private static String str(Map<String,Object> props, String key, String def) {
    if (props == null) return def;
    Object v = props.get(key);
    return v instanceof String s ? s : def;
  }

  private static boolean bool(Map<String,Object> props, String key, boolean def) {
    if (props == null) return def;
    Object v = props.get(key);
    if (v instanceof Boolean b) return b;
    if (v instanceof String s) {
      return "true".equalsIgnoreCase(s) || "1".equals(s);
    }
    return def;
  }

  private String defaultScriptName() {
    VnScene vn = currentVn();
    if (vn != null && vn.getState() != null) {
      String source = VnEntryScriptResolver.normalizeScriptKey(vn.getState().getSourceScriptName());
      if (source != null) return source;
    }
    String resolved = VnEntryScriptResolver.resolveEntryScript(null, null);
    if (resolved != null) return resolved;
    return DEFAULT_ENTRY_SCRIPT;
  }
}
