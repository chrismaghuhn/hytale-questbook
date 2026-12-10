package de.questbook.model;

import java.util.ArrayList;
import java.util.List;

/** A heading in the chapter list, e.g. "Hauptreihe" or "Nebenquests". */
public final class ChapterGroup {

    public String id;
    public String title;
    public List<Chapter> chapters = new ArrayList<>();
}
