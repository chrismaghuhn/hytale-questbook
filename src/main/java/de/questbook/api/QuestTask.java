package de.questbook.api;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;

import java.util.List;

/**
 * Base class of every task type. A task counts up to {@link #required()}.
 *
 * New task types: extend this class, then register it in {@link TaskTypes}
 * (for example from another plugin with TaskTypes.register("my_type", MyTask.class)).
 * Gson fills the fields from quests.json; the "type" key picks the class.
 */
public abstract class QuestTask {

    /** Optional custom text shown instead of the generated one. */
    public String title;
    /** Optional item id used as the icon. */
    public String icon;
    public int amount = 1;

    /** The JSON "type" of this task. */
    public abstract String type();

    public int required() {
        return Math.max(1, amount);
    }

    /** False for tasks that are always done once (then "amount" is hidden in the editor). */
    public boolean hasAmount() {
        return true;
    }

    /** Text for the quest book, e.g. "Baue 10x Steinblock ab". */
    public abstract Message describe(Lang l);

    /** Item id for the icon, or null. */
    public String iconItem() {
        return blank(icon) ? null : icon;
    }

    /** Amount added for a game event (block broken, item crafted, ...). 0 = does not match. */
    public int onEvent(QuestEvent event) {
        return 0;
    }

    /**
     * Detection tasks report what the player has right now (e.g. items carried).
     * Return -1 if this task does not detect anything by itself.
     */
    public int scan(TaskContext ctx) {
        return -1;
    }

    /** True if the player finishes this task with the "Abgeben"/"Abhaken" button. */
    public boolean manual() {
        return false;
    }

    /** Hand-in by button. Returns how much was added (at most {@code missing}). */
    public int submit(TaskContext ctx, int missing) {
        return 0;
    }

    /** Label of the hand-in button for this task. */
    public String submitLabel(Lang l) {
        return l.t("submit.default");
    }

    /** Problems in the JSON (missing fields, ...). */
    public void validate(String where, List<String> problems) {
    }

    protected static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
