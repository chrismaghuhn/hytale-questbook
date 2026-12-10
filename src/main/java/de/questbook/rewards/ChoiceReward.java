package de.questbook.rewards;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import de.questbook.api.QuestReward;
import de.questbook.api.RewardOption;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;

import java.util.ArrayList;
import java.util.List;

/** "choice": the player picks one of {@code options} in the quest book. */
public class ChoiceReward extends QuestReward {

    public List<Option> options = new ArrayList<>();

    /** One option: an item and an amount. */
    public static final class Option {
        public String item;
        public int amount = 1;
        public String title;
    }

    @Override
    public String type() {
        return "choice";
    }

    @Override
    public Message describe(Lang l) {
        return Message.raw(blank(title) ? l.t("reward.choice") : title);
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        return i != null ? i : options.isEmpty() ? null : options.get(0).item;
    }

    @Override
    public boolean isChoice() {
        return true;
    }

    @Override
    public List<RewardOption> options(Lang l) {
        List<RewardOption> out = new ArrayList<>();
        for (Option o : options) {
            Message text = !blank(o.title) ? Message.raw(o.title)
                    : Message.raw(Math.max(1, o.amount) + "x ").insert(Texts.itemName(o.item));
            out.add(new RewardOption(o.item, text));
        }
        return out;
    }

    @Override
    public List<ItemStack> items(TaskContext ctx, int choice) {
        if (choice < 0 || choice >= options.size()) {
            return List.of();
        }
        Option o = options.get(choice);
        return List.of(new ItemStack(o.item, Math.max(1, o.amount)));
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (options == null || options.isEmpty()) {
            problems.add(where + ": choice reward without \"options\".");
            return;
        }
        for (Option o : options) {
            if (o == null || blank(o.item)) {
                problems.add(where + ": choice option without \"item\".");
            }
        }
    }
}
