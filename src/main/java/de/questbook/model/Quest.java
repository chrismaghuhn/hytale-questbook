package de.questbook.model;

import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;

import java.util.ArrayList;
import java.util.List;

/** A node in the quest tree. */
public final class Quest {

    public String id;
    public String title;
    public String description = "";
    /** Item id shown on the node. */
    public String icon;
    /** Position in the tree, in grid cells (can be negative or have decimals). */
    public double x;
    public double y;
    /** Node size factor, 1 = normal, 1.5 = big (e.g. a boss or chapter goal). */
    public double size = 1.0;
    /** Quest ids that must be finished first. These draw the lines of the tree. */
    public List<String> requires = new ArrayList<>();
    /** "all" (default) = every task, "any" = one task is enough. */
    public String mode = "all";
    /** true = in a team, one member claims the rewards for everyone. false (default) = every member claims his own. */
    public boolean teamReward = false;
    public List<QuestTask> tasks = new ArrayList<>();
    public List<QuestReward> rewards = new ArrayList<>();

    public transient Chapter chapter;
    /** Lower-case text for the search: title, description, chapter, all task and reward fields. */
    public transient String searchText = "";

    public boolean anyTask() {
        return "any".equalsIgnoreCase(mode);
    }
}
