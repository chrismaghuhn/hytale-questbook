package de.questbook.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Root of quests.json: ChapterGroup -> Chapter -> Quest, plus reusable loot tables. */
public final class QuestBookData {

    public String title = "Questbuch";
    public Map<String, LootTable> lootTables = new LinkedHashMap<>();
    public List<ChapterGroup> groups = new ArrayList<>();
}
