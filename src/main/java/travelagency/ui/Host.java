package travelagency.ui;

import java.nio.file.Path;

/** What a page can ask the app itself to do. */
public interface Host {

    void signOut();

    boolean isDark();

    void setDark(boolean dark);

    /** Opens a file in whichever program the computer uses for it. */
    void openFile(Path file);

    /** Saves a copy of all data. */
    void backUp(Path file);

    /** Replaces all data with a backup and signs out. The current data is kept beside it. */
    void restore(Path file);
}
