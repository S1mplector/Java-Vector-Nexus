package com.jvn.core.rpg;

import java.io.Serializable;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** The player's quests by id. */
public class QuestLog implements Serializable {
  private final Map<String, Quest> quests = new HashMap<>();

  /** Adds a quest, replacing one with the same id. Quests without an id are ignored. */
  public void add(Quest quest) {
    if (quest != null && quest.getId() != null) quests.put(quest.getId(), quest);
  }

  /** Returns the quest with this id, or {@code null} if there is none. */
  public Quest get(String id) { return quests.get(id); }

  /** Returns a live view of the quests, in no particular order. */
  public Collection<Quest> all() { return quests.values(); }
}
