package de.questbook.api;

import de.questbook.tasks.BreakBlockTask;
import de.questbook.tasks.CheckmarkTask;
import de.questbook.tasks.CraftTask;
import de.questbook.tasks.ItemTask;
import de.questbook.tasks.KillTask;
import de.questbook.tasks.LocationTask;
import de.questbook.tasks.ObserveTask;
import de.questbook.tasks.StageTask;

/** All known task types. Other plugins can add their own before quests are loaded. */
public final class TaskTypes {

    public static final TypeRegistry<QuestTask> REGISTRY = new TypeRegistry<>(QuestTask.class);

    static {
        register("item", ItemTask.class);
        register("break", BreakBlockTask.class);
        register("craft", CraftTask.class);
        register("checkmark", CheckmarkTask.class);
        register("kill", KillTask.class);
        register("location", LocationTask.class);
        register("stage", StageTask.class);
        register("observe", ObserveTask.class);
    }

    private TaskTypes() {
    }

    public static void register(String type, Class<? extends QuestTask> cls) {
        REGISTRY.register(type, cls);
    }
}
