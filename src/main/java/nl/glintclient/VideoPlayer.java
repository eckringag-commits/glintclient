package nl.glintclient;

import java.io.IOException;
import java.nio.file.Path;

/** A small video window that floats above the game. There is one for Windows and one for the Mac. */
public interface VideoPlayer {
    enum Key { NEXT, PREVIOUS, K, M, SPACE }

    static VideoPlayer create() {
        return MediaBridge.mac() ? new MacVideo() : new VideoWindow();
    }

    /** Opens the window; the folder keeps logins and temporary files. */
    void open(String url, Path folder) throws IOException, InterruptedException;

    boolean isOpen();

    void place(int x, int y, int width, int height);

    void key(Key key);

    /** Goes to the next video when one is over; only the Mac window can do this. */
    default void autoScroll(boolean on) {
    }

    /** Goes up every time the player asks, inside the video window, to go back to the game. */
    default int returns() {
        return 0;
    }

    void close() throws InterruptedException;
}
