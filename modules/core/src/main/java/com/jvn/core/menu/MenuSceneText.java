package com.jvn.core.menu;

import com.jvn.core.localization.Localization;
import com.jvn.core.text.TextValues;

/** Text helpers shared by the menu scenes. */
final class MenuSceneText {
  private MenuSceneText() {}

  /**
   * Translates a text from a menu's file.
   *
   * @return the text in the player's language, an empty text if it is blank, or {@code null} for {@code null}
   */
  static String resolveDisplayText(String raw) {
    if (raw == null) return null;
    String value = raw.trim();
    if (value.isEmpty()) return "";
    return Localization.translateText(raw);
  }

  /** Turns an id such as {@code load_game} into a label such as "Load Game". Blank ids give "Item". */
  static String titleize(String raw) {
    return TextValues.capitalizeWords(TextValues.trimOr(raw, "item").replace('_', ' ').replace('-', ' '));
  }

  /**
   * Returns a line with the size of the party and its health, or {@code null} if the data isn't a
   * {@code RpgState}.
   */
  static String summarizeRpgState(Object rpg) {
    if (rpg instanceof com.jvn.core.rpg.RpgState state) {
      int party = state.getActors().size();
      double totalHp = state.getActors().values().stream().mapToDouble(com.jvn.core.rpg.RpgStats::getHp).sum();
      double totalMax = state.getActors().values().stream().mapToDouble(com.jvn.core.rpg.RpgStats::getMaxHp).sum();
      return "Party " + party + " • HP " + Math.round(totalHp) + "/" + Math.round(totalMax);
    }
    return null;
  }
}
