package com.jvn.fx.menu;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.core.audio.AudioFacade;
import com.jvn.core.menu.MainMenuScene;
import com.jvn.core.menu.config.MenuActionType;
import com.jvn.core.vn.VnSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class MenuSoundsTest {
  private static class Recorder implements AudioFacade {
    final List<String> played = new ArrayList<>();
    boolean muted;
    float volume = 1;
    @Override public void playSfx(String id) { played.add(id); }
    @Override public void playBgm(String id, boolean loop) { fail("Unexpected BGM change"); }
    @Override public void stopBgm() { fail("Unexpected BGM stop"); }
    @Override public boolean isMuted() { return muted; }
    @Override public float getSfxVolume() { return volume; }
  }

  private static Properties theme() {
    var props = new Properties();
    props.setProperty("menuMoveSfx", "move.wav");
    props.setProperty("menuConfirmSfx", "yes.wav");
    props.setProperty("menuBackSfx", "back.wav");
    props.setProperty("menuAdjustSfx", "tick.wav");
    return props;
  }

  private final Recorder audio = new Recorder();
  private final MainMenuScene menu = new MainMenuScene(null, new VnSettings(), null, "entry.vns", audio);
  private long now;
  private final MenuSounds sounds = new MenuSounds(theme(), () -> now);

  @Test void onlyNewSelectionsPlayAndRapidMovesNeverSwallowConfirmation() {
    menu.setSelected(0);
    sounds.moved(menu, -1);
    int before = menu.getSelected();
    menu.moveSelection(1);
    now += 20_000_000;
    sounds.moved(menu, before);
    sounds.activate(menu, MenuActionType.SETTINGS_MENU);
    now += 100_000_000;
    sounds.moved(menu, menu.getSelected());
    int last = menu.getSelected();
    menu.setSelected(-1);
    sounds.moved(menu, last);
    assertEquals(List.of("move.wav", "yes.wav"), audio.played);
    menu.setSelected(0);
    sounds.moved(menu, -1);
    assertEquals(List.of("move.wav", "yes.wav", "move.wav"), audio.played);
  }

  @Test void actionsUseTheirOwnCuesAndRespectSilence() {
    sounds.activate(menu, MenuActionType.NOOP);
    sounds.activate(menu, MenuActionType.BACK);
    sounds.activate(menu, MenuActionType.MAIN_MENU);
    sounds.adjust(menu);
    sounds.activate(menu, MenuActionType.NEW_GAME);
    audio.muted = true;
    sounds.back(menu);
    audio.muted = false;
    audio.volume = 0;
    sounds.confirm(menu);
    assertEquals(List.of("back.wav", "back.wav", "tick.wav", "yes.wav"), audio.played);
  }

  @Test void unconfiguredGamesAndClearedPathsStaySilentAfterThemeReload() {
    var t = MenuTheme.defaults();
    t.getSounds().confirm(menu);
    t.apply(theme());
    t.getSounds().confirm(menu);
    var blank = new Properties();
    blank.setProperty("menuConfirmSfx", "  ");
    t.apply(blank);
    t.getSounds().confirm(menu);
    t.getSounds().back(menu);
    sounds.confirm(new MainMenuScene(null, new VnSettings(), null, "entry.vns", null));
    assertEquals(List.of("yes.wav"), audio.played);
  }
}
