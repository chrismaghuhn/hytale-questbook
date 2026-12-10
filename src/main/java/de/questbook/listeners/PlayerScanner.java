package de.questbook.listeners;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.api.TaskContext;

/**
 * Every few seconds: checks detection tasks of all online players (items carried, location, stages),
 * on each player's world thread. So these quests finish without opening the book.
 */
public final class PlayerScanner implements Runnable {

    private final QuestManager quests;

    public PlayerScanner(QuestManager quests) {
        this.quests = quests;
    }

    @Override
    public void run() {
        Universe universe = Universe.get();
        if (universe == null) {
            return;
        }
        for (PlayerRef player : universe.getPlayers()) {
            Ref<EntityStore> ref = player.getReference();
            if (ref == null || !ref.isValid()) {
                continue;
            }
            Store<EntityStore> store = ref.getStore();
            World world = store.getExternalData().getWorld();
            if (world == null) {
                continue;
            }
            world.execute(() -> {
                if (ref.isValid()) {
                    quests.scan(new TaskContext(ref, store, player));
                }
            });
        }
    }
}
