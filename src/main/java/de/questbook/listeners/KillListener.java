package de.questbook.listeners;

import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathSystems;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import de.questbook.QuestManager;
import de.questbook.api.QuestEvent;

import java.util.ArrayList;
import java.util.List;

/** Counts NPCs a player kills (also with arrows and other projectiles) for "kill" tasks. */
public final class KillListener extends DeathSystems.OnDeathSystem {

    private final QuestManager quests;

    public KillListener(QuestManager quests) {
        this.quests = quests;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return NPCComponent.getComponentType();
    }

    @Override
    public void onComponentAdded(Ref<EntityStore> ref, DeathComponent death, Store<EntityStore> store,
                                 CommandBuffer<EntityStore> buffer) {
        Damage info = death.getDeathInfo();
        if (info == null || !(info.getSource() instanceof Damage.EntitySource source)) {
            return;
        }
        Ref<EntityStore> killerRef = source.getRef();
        if (killerRef == null || !killerRef.isValid()) {
            return;
        }
        PlayerRef killer = store.getComponent(killerRef, PlayerRef.getComponentType());
        NPCComponent npc = store.getComponent(ref, NPCComponent.getComponentType());
        if (killer == null || npc == null) {
            return;
        }
        String typeId = npc.getNPCTypeId();
        String roleName = npc.getRoleName();
        String id = typeId != null ? typeId : roleName;
        if (id == null) {
            return;
        }
        List<String> aliases = new ArrayList<>();
        if (roleName != null && !roleName.equals(id)) {
            aliases.add(roleName);
        }
        quests.onEvent(killer, new QuestEvent(QuestEvent.KILL, id, 1, aliases));
    }
}
