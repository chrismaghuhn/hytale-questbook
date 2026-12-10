package de.questbook.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.ui.QuestBookPage;

/** Opens the quest book page for a player. Must run on the player's world thread. */
public final class QuestBookOpener {

    private QuestBookOpener() {
    }

    public static boolean open(QuestManager quests, Ref<EntityStore> ref, Store<EntityStore> store, PlayerRef player,
                               String chapterId, String questId) {
        Player p = store.getComponent(ref, Player.getComponentType());
        if (p == null) {
            return false;
        }
        p.getPageManager().openCustomPage(ref, store, new QuestBookPage(player, quests, chapterId, questId));
        return true;
    }

    /** Opens the book for any online player (switches to that player's world thread). */
    public static void openFor(QuestManager quests, PlayerRef player, String chapterId, String questId) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) {
            return;
        }
        Store<EntityStore> store = ref.getStore();
        store.getExternalData().getWorld().execute(() -> {
            if (ref.isValid()) {
                open(quests, ref, store, player, chapterId, questId);
            }
        });
    }
}
