package de.questbook.ui;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.data.PlayerProgress;

/** Shows, updates or removes the pinned-quests HUD of a player. */
public final class HudService {

    private final QuestManager quests;

    public HudService(QuestManager quests) {
        this.quests = quests;
    }

    /** Safe to call from any thread: the work runs on the player's world thread. */
    public void refresh(PlayerRef player) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) {
            return;
        }
        Store<EntityStore> store = ref.getStore();
        World world = store.getExternalData().getWorld();
        if (world == null) {
            return;
        }
        world.execute(() -> {
            if (ref.isValid()) {
                apply(player, ref, store);
            }
        });
    }

    private void apply(PlayerRef player, Ref<EntityStore> ref, Store<EntityStore> store) {
        Player p = store.getComponent(ref, Player.getComponentType());
        if (p == null) {
            return;
        }
        HudManager hud = p.getHudManager();
        PlayerProgress progress = quests.progress(player.getUuid());
        // forget pins of quests that were removed from quests.json or are already claimed
        progress.pinned.removeIf(id -> quests.registry().quest(id) == null || progress.isClaimed(id));

        CustomUIHud current = hud.getCustomHud(QuestHud.KEY);
        if (progress.pinned.isEmpty()) {
            if (current != null) {
                hud.removeCustomHud(player, QuestHud.KEY);
            }
            return;
        }
        if (current instanceof QuestHud questHud) {
            questHud.refresh();
        } else {
            if (current != null) {
                hud.removeCustomHud(player, QuestHud.KEY); // left over from before a reload
            }
            hud.addCustomHud(player, new QuestHud(player, quests));
        }
    }
}
