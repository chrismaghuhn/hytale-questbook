package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;

import java.util.List;

/**
 * "stage": done when the player has the stage (progress flag) {@code stage}.
 * Stages come from "stage" rewards, /questadmin stage, or other plugins (QuestManager.setStage).
 */
public class StageTask extends QuestTask {

    public String stage;

    @Override
    public String type() {
        return "stage";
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
        return Message.raw(blank(title) ? l.t("task.stage", stage) : title);
    }

    @Override
    public int scan(TaskContext ctx) {
        return ctx.progress().hasStage(stage) ? 1 : 0;
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(stage)) {
            problems.add(where + ": stage task without \"stage\".");
        }
    }
}
