package de.questbook.rewards;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.QuestBookPlugin;
import de.questbook.api.QuestReward;
import de.questbook.api.TaskContext;

import java.util.List;

/**
 * "stage": sets a stage (progress flag) for the player, or removes it with "remove": true.
 * Stages can open chapters ("requiresStages") and finish "stage" tasks.
 */
public class StageReward extends QuestReward {

    public String stage;
    public boolean remove = false;

    @Override
    public String type() {
        return "stage";
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        return Message.raw(remove ? l.t("reward.stage.remove", stage) : l.t("reward.stage.add", stage));
    }

    @Override
    public void grant(TaskContext ctx) {
        QuestBookPlugin.get().manager().setStage(ctx, stage, !remove);
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(stage)) {
            problems.add(where + ": stage reward without \"stage\".");
        }
    }
}
