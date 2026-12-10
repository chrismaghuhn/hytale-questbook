package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;

import java.util.List;

/**
 * "item": have {@code amount} of {@code item}.
 * consume=false: found in the inventory automatically. consume=true: handed in with the button (items are taken).
 */
public class ItemTask extends QuestTask {

    public String item;
    public boolean consume = false;

    @Override
    public String type() {
        return "item";
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        String k = consume ? "task.item.give" : "task.item.get";
        return Message.raw(l.t(k + ".prefix", required())).insert(Texts.itemName(item)).insert(l.m(k + ".suffix"));
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        return i != null ? i : item;
    }

    @Override
    public int scan(TaskContext ctx) {
        return consume ? -1 : ctx.countItem(item);
    }

    @Override
    public boolean manual() {
        return consume;
    }

    @Override
    public int submit(TaskContext ctx, int missing) {
        return consume ? ctx.removeItem(item, missing) : 0;
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(item)) {
            problems.add(where + ": item task without \"item\".");
        }
    }
}
