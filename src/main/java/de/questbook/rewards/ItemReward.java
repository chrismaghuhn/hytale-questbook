package de.questbook.rewards;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import de.questbook.api.QuestReward;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;

import java.util.List;

/** "item": gives {@code amount} of {@code item}. */
public class ItemReward extends QuestReward {

    public String item;
    public int amount = 1;

    @Override
    public String type() {
        return "item";
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        return Message.raw(count() + "x ").insert(Texts.itemName(item));
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        return i != null ? i : item;
    }

    @Override
    public List<ItemStack> items(TaskContext ctx, int choice) {
        return List.of(new ItemStack(item, count()));
    }

    private int count() {
        return Math.max(1, amount);
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(item)) {
            problems.add(where + ": item reward without \"item\".");
        }
    }
}
