package de.questbook.model;

import com.hypixel.hytale.server.core.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** A reusable pool of random rewards ("lootTables" in quests.json). */
public final class LootTable {

    public String title;
    public String icon;
    /** How many entries are drawn. */
    public int rolls = 1;
    public List<Entry> entries = new ArrayList<>();

    /** One possible drop. Chance = weight / sum of all weights. */
    public static final class Entry {
        public String item;
        public int amount = 1;
        /** Optional range instead of a fixed amount. */
        public int min;
        public int max;
        public int weight = 1;

        public int minAmount() {
            return min > 0 ? min : Math.max(1, amount);
        }

        public int maxAmount() {
            return Math.max(minAmount(), max > 0 ? max : Math.max(1, amount));
        }
    }

    public int totalWeight() {
        int sum = 0;
        for (Entry e : entries) {
            sum += Math.max(0, e.weight);
        }
        return sum;
    }

    /** Draws {@code times} entries. */
    public List<ItemStack> roll(int times) {
        List<ItemStack> out = new ArrayList<>();
        int total = totalWeight();
        if (total <= 0) {
            return out;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < Math.max(1, times); i++) {
            int pick = rnd.nextInt(total);
            for (Entry e : entries) {
                pick -= Math.max(0, e.weight);
                if (pick < 0) {
                    int amount = rnd.nextInt(e.minAmount(), e.maxAmount() + 1);
                    out.add(new ItemStack(e.item, amount));
                    break;
                }
            }
        }
        return out;
    }
}
