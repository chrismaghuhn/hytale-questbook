package de.questbook.listeners;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.event.events.ecs.CraftRecipeEvent;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.api.QuestEvent;

/** Counts crafted items for "craft" tasks. */
public final class CraftListener extends EntityEventSystem<EntityStore, CraftRecipeEvent.Post> {

    private final QuestManager quests;

    public CraftListener(QuestManager quests) {
        super(CraftRecipeEvent.Post.class);
        this.quests = quests;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return PlayerRef.getComponentType();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> buffer, CraftRecipeEvent.Post event) {
        if (event.isCancelled()) {
            return;
        }
        PlayerRef player = chunk.getComponent(index, PlayerRef.getComponentType());
        CraftingRecipe recipe = event.getCraftedRecipe();
        if (player == null || recipe == null) {
            return;
        }
        int crafts = Math.max(1, event.getQuantity());
        MaterialQuantity[] outputs = recipe.getOutputs();
        if (outputs != null && outputs.length > 0) {
            for (MaterialQuantity out : outputs) {
                count(player, out, crafts);
            }
        } else {
            count(player, recipe.getPrimaryOutput(), crafts);
        }
    }

    private void count(PlayerRef player, MaterialQuantity out, int crafts) {
        if (out == null || out.getItemId() == null) {
            return;
        }
        quests.onEvent(player, new QuestEvent(QuestEvent.CRAFT, out.getItemId(), Math.max(1, out.getQuantity()) * crafts));
    }
}
