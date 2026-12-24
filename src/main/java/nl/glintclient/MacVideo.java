package nl.glintclient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.TimeUnit;

/** Runs video.js with osascript, which is part of every Mac. */
public final class MacVideo implements VideoPlayer {
    private Process process;
    private Path commands;
    private Path state;

    static Path script(Path folder, String name) throws IOException {
        Files.createDirectories(folder);
        Path file = folder.resolve(name);
        try (InputStream in = MacVideo.class.getResourceAsStream("/assets/glintclient/" + name)) {
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
        return file.toAbsolutePath();
    }

    @Override
    public void open(String url, Path folder) throws IOException, InterruptedException {
        close();
        Path script = script(folder, "video.js");
        commands = folder.resolve("commands.txt").toAbsolutePath();
        state = folder.resolve("state.txt").toAbsolutePath();
        Files.writeString(commands, "");
        Files.deleteIfExists(state);
        process = new ProcessBuilder("/usr/bin/osascript", "-l", "JavaScript", script.toString(), url,
                commands.toString(), state.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(folder.resolve("video-error.txt").toFile()).start();
        for (int i = 0; i < 80 && !Files.exists(state); i++) {
            if (process.waitFor(150, TimeUnit.MILLISECONDS)) {
                throw new IOException("the video window stopped: " + Files.readString(folder.resolve("video-error.txt")).strip());
            }
        }
        if (!Files.exists(state)) throw new IOException("the video window did not open");
    }

    private void send(String line) {
        if (!isOpen()) return;
        try {
            Files.writeString(commands, line + "\n", StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("[Glint Client] Video command failed: " + e);
        }
    }

    @Override
    public boolean isOpen() {
        return process != null && process.isAlive();
    }

    @Override
    public void place(int x, int y, int width, int height) {
        send("PLACE " + x + " " + y + " " + width + " " + height);
    }

    @Override
    public void key(Key key) {
        send("KEY " + switch (key) {
            case NEXT -> "DOWN";
            case PREVIOUS -> "UP";
            default -> key.name();
        });
    }

    /** Clicks at a place in the window, counted from the bottom left; for the test. */
    public void click(int x, int y) {
        send("CLICK " + x + " " + y);
    }

    @Override
    public int returns() {
        try {
            String[] lines = Files.readString(state).split("\n");
            return Integer.parseInt(lines[lines.length - 1].trim());
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    /** Place on the first line, title of the page on the second; for the test. */
    public String state() throws IOException {
        return Files.readString(state);
    }

    @Override
    public void close() throws InterruptedException {
        if (process == null) return;
        send("QUIT");
        if (!process.waitFor(3, TimeUnit.SECONDS)) process.destroy();
        process = null;
    }
}
