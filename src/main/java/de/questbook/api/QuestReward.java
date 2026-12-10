package de.questbook.api;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.ItemStack;

import java.util.List;

/**
 * Base class of every reward type.
 *
 * Claiming works in two steps, so nothing is paid out when the inventory is full:
 * 1. {@link #items} says which items the reward gives (the quest manager checks the space and gives them),
 * 2. {@link #grant} does everything else (commands, stages, ...).
 *
 * New reward types: extend this class and register it in {@link RewardTypes}.
 */
public abstract class QuestReward {

    /** Optional custom text. */
    public String title;
    /** Optional item id used as the icon. */
    public String icon;

    /** The JSON "type" of this reward. */
    public abstract String type();

    public abstract Message describe(Lang l);

    /** Item id for the icon, or null. */
    public String iconItem() {
        return blank(icon) ? null : icon;
    }

    /**
     * Items to give. {@code choice} is the option the player picked (only for {@link #isChoice()} rewards, else -1).
     * Random rewards ({@link #random()}) roll here; the manager stores the roll so it cannot be re-rolled.
     */
    public List<ItemStack> items(TaskContext ctx, int choice) {
        return List.of();
    }

    /** Everything that is not an item (commands, stages, ...). Called after the items were given. */
    public void grant(TaskContext ctx) {
    }

    /** True if {@link #items} gives a random result. */
    public boolean random() {
        return false;
    }

    /** True if the player must pick one of {@link #options(Lang)}. */
    public boolean isChoice() {
        return false;
    }

    /** Rows shown under the reward: the options of a choice, or the possible loot of a random reward. */
    public List<RewardOption> options(Lang l) {
        return List.of();
    }

    public void validate(String where, List<String> problems) {
    }

    protected static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
