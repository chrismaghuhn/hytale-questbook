package de.questbook.api;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestBookPlugin;
import de.questbook.data.PlayerProgress;

/**
 * The player a task or reward works on, with inventory helpers.
 * Only use it on the player's world thread (UI clicks, ECS systems and the scanner already run there).
 */
public record TaskContext(Ref<EntityStore> ref, ComponentAccessor<EntityStore> accessor, PlayerRef player) {

    /** Quest progress and stages of this player. */
    public PlayerProgress progress() {
        return QuestBookPlugin.get().manager().progress(player.getUuid());
    }

    /** The world the player is in, or null. */
    public World world() {
        if (ref == null || !ref.isValid()) {
            return null;
        }
        return ref.getStore().getExternalData().getWorld();
    }

    /** Hotbar, storage and backpack. */
    public CombinedItemContainer inventory() {
        return InventoryComponent.getCombined(accessor, ref, InventoryComponent.HOTBAR_STORAGE_BACKPACK);
    }

    public int countItem(String itemId) {
        CombinedItemContainer inv = inventory();
        if (inv == null || itemId == null) {
            return 0;
        }
        return inv.countItemStacks(s -> s != null && !s.isEmpty() && itemId.equals(s.getItemId()));
    }

    /** Takes up to {@code amount} items. Returns how many were taken. */
    public int removeItem(String itemId, int amount) {
        CombinedItemContainer inv = inventory();
        if (inv == null || itemId == null) {
            return 0;
        }
        int removed = 0;
        short capacity = inv.getCapacity();
        for (short slot = 0; slot < capacity && removed < amount; slot++) {
            ItemStack stack = inv.getItemStack(slot);
            if (stack == null || stack.isEmpty() || !itemId.equals(stack.getItemId())) {
                continue;
            }
            int take = Math.min(stack.getQuantity(), amount - removed);
            var tx = inv.removeItemStackFromSlot(slot, take);
            if (tx != null && tx.succeeded()) {
                removed += take;
            }
        }
        return removed;
    }
}
