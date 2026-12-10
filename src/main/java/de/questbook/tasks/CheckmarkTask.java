package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;

/** "checkmark": done with one click. Good for story or tutorial quests. */
public class CheckmarkTask extends QuestTask {

    @Override
    public String type() {
        return "checkmark";
    }

    @Override
    public int required() {
        return 1;
    }

    @Override
    public boolean hasAmount() {
        return false;
    }

    @Override
    public Message describe(Lang l) {
        return Message.raw(blank(title) ? l.t("task.checkmark") : title);
    }

    @Override
    public boolean manual() {
        return true;
    }

    @Override
    public int submit(TaskContext ctx, int missing) {
        return missing;
    }

    @Override
    public String submitLabel(Lang l) {
        return l.t("submit.checkmark");
    }
}
