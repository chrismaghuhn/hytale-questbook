package de.questbook.rewards;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import de.questbook.QuestBookPlugin;
import de.questbook.api.QuestReward;
import de.questbook.api.RewardOption;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;
import de.questbook.model.LootTable;

import java.util.ArrayList;
import java.util.List;

/** "loot_table": draws random items from a table in "lootTables". {@code rolls} overrides the table's rolls. */
public class LootTableReward extends QuestReward {

    public String table;
    public int rolls;

    @Override
    public String type() {
        return "loot_table";
    }

    private LootTable lootTable() {
        return QuestBookPlugin.get().manager().registry().data().lootTables.get(table);
    }

    private int drawCount(LootTable t) {
        return rolls > 0 ? rolls : Math.max(1, t.rolls);
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        LootTable t = lootTable();
        if (t == null) {
            return l.m("reward.loot");
        }
        String name = blank(t.title) ? l.t("reward.loot") : t.title;
        int n = drawCount(t);
        return Message.raw(name + (n > 1 ? l.t("reward.loot.rolls", n) : "") + l.t("reward.loot.possible"));
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        if (i != null) {
            return i;
        }
        LootTable t = lootTable();
        if (t == null) {
            return null;
        }
        if (!blank(t.icon)) {
            return t.icon;
        }
        return t.entries.isEmpty() ? null : t.entries.get(0).item;
    }

    @Override
    public boolean random() {
        return true;
    }

    @Override
    public List<RewardOption> options(Lang l) {
        LootTable t = lootTable();
        List<RewardOption> out = new ArrayList<>();
        if (t == null) {
            return out;
        }
        int total = t.totalWeight();
        for (LootTable.Entry e : t.entries) {
            int min = e.minAmount();
            int max = e.maxAmount();
            String amount = min == max ? min + "x " : min + "-" + max + "x ";
            long percent = total <= 0 ? 0 : Math.round(100.0 * Math.max(0, e.weight) / total);
            out.add(new RewardOption(e.item, Message.raw(amount).insert(Texts.itemName(e.item))
                    .insert(Message.raw("  (" + percent + " %)").color("#878e9c"))));
        }
        return out;
    }

    @Override
    public List<ItemStack> items(TaskContext ctx, int choice) {
        LootTable t = lootTable();
        return t == null ? List.of() : t.roll(drawCount(t));
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(table)) {
            problems.add(where + ": loot_table reward without \"table\".");
        }
    }
}
