package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import de.questbook.api.QuestEvent;
import de.questbook.api.QuestTask;

import java.util.List;

/**
 * "kill": kill {@code amount} NPCs whose type matches {@code target}.
 * "*" and "," work: "Wolf_*", "Skeleton*,Zombie*". The NPC types are the role names (e.g. Wolf_Black, Spider).
 */
public class KillTask extends QuestTask {

    public String target;
    /** Name shown in the book, e.g. "Wölfe". Without it the target is shown. */
    public String name;

    @Override
    public String type() {
        return "kill";
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        return l.m("task.kill", required(), blank(name) ? target : name);
    }

    @Override
    public int onEvent(QuestEvent event) {
        return QuestEvent.KILL.equals(event.kind()) && event.matches(target) ? event.amount() : 0;
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(target)) {
            problems.add(where + ": kill task without \"target\".");
        }
    }
}
