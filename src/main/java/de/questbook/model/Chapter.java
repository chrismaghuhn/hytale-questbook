package de.questbook.model;

import java.util.ArrayList;
import java.util.List;

/** One page of the quest book with its own quest tree. */
public final class Chapter {

    public String id;
    public String title;
    /** Item id shown in the chapter list. */
    public String icon;
    public String description = "";
    /** Quest ids (from any chapter) that must be finished before this chapter opens. Empty = always open. */
    public List<String> requires = new ArrayList<>();
    /** Stages (progress flags) the player must have before this chapter opens. */
    public List<String> requiresStages = new ArrayList<>();
    public List<Quest> quests = new ArrayList<>();

    public transient ChapterGroup group;
}
