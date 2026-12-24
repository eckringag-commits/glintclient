package nl.glintclient;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A small window of the Edge, Chrome or Brave that is already installed, always on top. It has its own profile,
 * so you log in there once and your normal browser is left alone. Windows only; call it from one thread.
 */
public final class VideoWindow implements VideoPlayer {
    private static final int WM_CLOSE = 0x0010;
    private static final int WM_KEYDOWN = 0x0100;
    private static final int WM_KEYUP = 0x0101;
    private static final HWND TOPMOST = new HWND(Pointer.createConstant(-1L));
    private static final int SPACE = 0x20;
    private static final int UP = 0x26;
    private static final int DOWN = 0x28;

    private Process process;
    private HWND window;

    public static Path browser() {
        for (String app : new String[] {"Microsoft\\Edge\\Application\\msedge.exe", "Google\\Chrome\\Application\\chrome.exe",
                "BraveSoftware\\Brave-Browser\\Application\\brave.exe"}) {
            for (String variable : new String[] {"ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA"}) {
                String root = System.getenv(variable);
                if (root != null && Files.isRegularFile(Path.of(root, app))) return Path.of(root, app);
            }
        }
        return null;
    }

    @Override
    public void open(String url, Path profile) throws IOException, InterruptedException {
        close();
        Path browser = browser();
        if (browser == null) throw new IOException("Edge, Chrome or Brave is not installed");
        Files.createDirectories(profile);
        process = new ProcessBuilder(browser.toString(), "--app=" + url,
                "--user-data-dir=" + profile.toAbsolutePath(), "--no-first-run", "--no-default-browser-check",
                "--autoplay-policy=no-user-gesture-required",
                // Keeps the video running while the game has the focus.
                "--disable-backgrounding-occluded-windows", "--disable-features=CalculateNativeWinOcclusion")
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        for (int i = 0; i < 100 && window == null; i++) {
            Thread.sleep(150);
            Set<Long> ids = new HashSet<>();
            ids.add(process.pid());
            process.descendants().forEach(p -> ids.add(p.pid()));
            window = find("Chrome_WidgetWin_1", ids);
        }
        if (window == null) throw new IOException("the browser window did not open");
    }

    private static String className(HWND h) {
        char[] name = new char[128];
        User32.INSTANCE.GetClassName(h, name, name.length);
        return Native.toString(name);
    }

    private static HWND find(String type, Set<Long> processes) {
        HWND[] result = new HWND[1];
        User32.INSTANCE.EnumWindows((h, data) -> {
            if (!User32.INSTANCE.IsWindowVisible(h) || !className(h).equals(type)) return true;
            IntByReference id = new IntByReference();
            User32.INSTANCE.GetWindowThreadProcessId(h, id);
            if (!processes.contains(Integer.toUnsignedLong(id.getValue()))) return true;
            result[0] = h;
            return false;
        }, null);
        return result[0];
    }

    /** Place of the game on the screen as x, y, width, height; null when it cannot be found or is minimized. */
    public static int[] gameArea() {
        HWND game = find("GLFW30", Set.of(ProcessHandle.current().pid()));
        RECT r = new RECT();
        if (game == null || !User32.INSTANCE.GetWindowRect(game, r) || r.left <= -30000) return null;
        return new int[] {r.left, r.top, r.right - r.left, r.bottom - r.top};
    }

    public static void focusGame() {
        HWND game = find("GLFW30", Set.of(ProcessHandle.current().pid()));
        if (game != null) User32.INSTANCE.SetForegroundWindow(game);
    }

    @Override
    public boolean isOpen() {
        return window != null && User32.INSTANCE.IsWindow(window);
    }

    @Override
    public void place(int x, int y, int width, int height) {
        if (isOpen()) {
            User32.INSTANCE.SetWindowPos(window, TOPMOST, x, y, width, height, WinUser.SWP_NOACTIVATE | WinUser.SWP_SHOWWINDOW);
        }
    }

    public int[] area() {
        RECT r = new RECT();
        User32.INSTANCE.GetWindowRect(window, r);
        return new int[] {r.left, r.top, r.right - r.left, r.bottom - r.top};
    }

    public boolean onTop() {
        return (User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE) & 0x8) != 0;
    }

    public String title() {
        char[] text = new char[512];
        User32.INSTANCE.GetWindowText(window, text, text.length);
        return Native.toString(text);
    }

    /** Presses a key in the video window, without taking the focus away from the game. */
    @Override
    public void key(Key key) {
        if (!isOpen()) return;
        int code = switch (key) {
            case NEXT -> DOWN;
            case PREVIOUS -> UP;
            case SPACE -> SPACE;
            case K -> 'K';
            case M -> 'M';
        };
        HWND[] target = {window};
        User32.INSTANCE.EnumChildWindows(window, (h, data) -> {
            if (!className(h).equals("Chrome_RenderWidgetHostHWND")) return true;
            target[0] = h;
            return false;
        }, null);
        long extended = code == UP || code == DOWN ? 1L << 24 : 0;
        long scan = (long) User32.INSTANCE.MapVirtualKeyEx(code, 0, null) << 16;
        User32.INSTANCE.PostMessage(target[0], WM_KEYDOWN, new WPARAM(code), new LPARAM(1 | scan | extended));
        User32.INSTANCE.PostMessage(target[0], WM_KEYUP, new WPARAM(code), new LPARAM(1 | scan | extended | 0xC0000000L));
    }

    @Override
    public void close() throws InterruptedException {
        if (isOpen()) User32.INSTANCE.PostMessage(window, WM_CLOSE, new WPARAM(0), new LPARAM(0));
        window = null;
        if (process == null) return;
        // Give the browser time to save the login.
        if (!process.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)) {
            List<ProcessHandle> children = process.descendants().toList();
            process.destroy();
            children.forEach(ProcessHandle::destroy);
        }
        process = null;
    }
}
