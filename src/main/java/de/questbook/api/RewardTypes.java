package de.questbook.api;

import de.questbook.rewards.ChoiceReward;
import de.questbook.rewards.CommandReward;
import de.questbook.rewards.ItemReward;
import de.questbook.rewards.LootTableReward;
import de.questbook.rewards.StageReward;

/** All known reward types. Other plugins can add their own before quests are loaded. */
public final class RewardTypes {

    public static final TypeRegistry<QuestReward> REGISTRY = new TypeRegistry<>(QuestReward.class);

    static {
        register("item", ItemReward.class);
        register("command", CommandReward.class);
        register("loot_table", LootTableReward.class);
        register("choice", ChoiceReward.class);
        register("stage", StageReward.class);
    }

    private RewardTypes() {
    }

    public static void register(String type, Class<? extends QuestReward> cls) {
        REGISTRY.register(type, cls);
    }
}
