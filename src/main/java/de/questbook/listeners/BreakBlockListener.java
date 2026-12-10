package de.questbook.listeners;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.api.QuestEvent;

/** Counts blocks a player breaks for "break" tasks. */
public final class BreakBlockListener extends EntityEventSystem<EntityStore, BreakBlockEvent> {

    private final QuestManager quests;

    public BreakBlockListener(QuestManager quests) {
        super(BreakBlockEvent.class);
        this.quests = quests;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return PlayerRef.getComponentType();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> buffer, BreakBlockEvent event) {
        if (event.isCancelled()) {
            return;
        }
        BlockType type = event.getBlockType();
        PlayerRef player = chunk.getComponent(index, PlayerRef.getComponentType());
        if (type == null || player == null) {
            return;
        }
        quests.onEvent(player, new QuestEvent(QuestEvent.BREAK, type.getId(), 1));
    }
}
