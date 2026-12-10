package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.api.QuestEvent;
import de.questbook.api.QuestTask;
import de.questbook.api.Texts;

import java.util.List;

/** "break": break {@code amount} blocks whose id matches {@code target} ("*" allowed, e.g. "Ore_Copper*"). */
public class BreakBlockTask extends QuestTask {

    public String target;

    @Override
    public String type() {
        return "break";
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        Message what = Texts.isPlainId(target) ? Texts.itemName(target) : Message.raw(target);
        return Message.raw(l.t("task.break.prefix", required())).insert(what).insert(l.m("task.break.suffix"));
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        if (i != null) {
            return i;
        }
        return Texts.isPlainId(target) ? target : null;
    }

    @Override
    public int onEvent(QuestEvent event) {
        return QuestEvent.BREAK.equals(event.kind()) && event.matches(target) ? event.amount() : 0;
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(target)) {
            problems.add(where + ": break task without \"target\".");
        }
    }
}
