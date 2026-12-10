package de.questbook.api;

import java.util.List;

/**
 * Something the player did that tasks can count.
 *
 * @param kind    "break", "craft", "kill" (others can be added by other plugins)
 * @param id      block / item / NPC id
 * @param amount  how many
 * @param aliases other names of the same thing (e.g. the NPC role name), also matched
 */
public record QuestEvent(String kind, String id, int amount, List<String> aliases) {

    public static final String BREAK = "break";
    public static final String CRAFT = "craft";
    public static final String KILL = "kill";

    public QuestEvent(String kind, String id, int amount) {
        this(kind, id, amount, List.of());
    }

    /** True if {@code pattern} matches the id or one of the aliases. */
    public boolean matches(String pattern) {
        if (Texts.matches(pattern, id)) {
            return true;
        }
        for (String alias : aliases) {
            if (Texts.matches(pattern, alias)) {
                return true;
            }
        }
        return false;
    }
}
