package de.questbook.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Saved progress of one player: progress/<uuid>.json. */
public final class PlayerProgress {

    public Map<String, QuestState> quests = new HashMap<>();

    /** Progress flags ("stages") set by rewards, admins or other plugins. */
    public Set<String> stages = new HashSet<>();

    /** Quest ids pinned to the HUD, oldest first. */
    public List<String> pinned = new ArrayList<>();

    /** Chosen language ("en" or "de"); null = server default. */
    public String language;

    /** Chosen size of the quest book window (index into QuestBookPage.SIZES). */
    public int bookSize = 0;

    /** Progress of one quest. */
    public static final class QuestState {
        /** Task index -> counted amount. */
        public Map<Integer, Integer> tasks = new HashMap<>();
        public boolean completed;
        public boolean claimed;
        /** Reward index -> rolled loot ("ItemId:amount"), kept until claimed so it cannot be re-rolled. */
        public Map<Integer, List<String>> rolled = new HashMap<>();
    }

    /** Gson leaves fields null when they are missing in older files. */
    public PlayerProgress fixNulls() {
        if (quests == null) {
            quests = new HashMap<>();
        }
        if (stages == null) {
            stages = new HashSet<>();
        }
        if (pinned == null) {
            pinned = new ArrayList<>();
        }
        for (QuestState s : quests.values()) {
            if (s.tasks == null) {
                s.tasks = new HashMap<>();
            }
            if (s.rolled == null) {
                s.rolled = new HashMap<>();
            }
        }
        return this;
    }

    public QuestState state(String questId) {
        return quests.computeIfAbsent(questId, k -> new QuestState());
    }

    public QuestState peek(String questId) {
        return quests.get(questId);
    }

    public boolean isCompleted(String questId) {
        QuestState s = quests.get(questId);
        return s != null && s.completed;
    }

    public boolean isClaimed(String questId) {
        QuestState s = quests.get(questId);
        return s != null && s.claimed;
    }

    public boolean hasStage(String stage) {
        return stage != null && stages.contains(stage);
    }

    public int taskCount(String questId, int taskIndex) {
        QuestState s = quests.get(questId);
        if (s == null) {
            return 0;
        }
        return s.tasks.getOrDefault(taskIndex, 0);
    }
}
