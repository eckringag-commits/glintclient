// A small video window for Glint Client on a Mac. It floats above the game, also in fullscreen. Run by osascript.
// Arguments: address, file with commands, file for the state. The game adds one command per line to the first file.
ObjC.import('Cocoa');
ObjC.import('WebKit');
ObjC.bindFunction('getppid', ['int', []]);

const ENDED = '\u2060\u2063\u2060';

function run(args) {
    const [address, commandFile, stateFile] = args;
    const parent = $.getppid();
    const app = $.NSApplication.sharedApplication;
    app.setActivationPolicy(1); // no icon in the Dock

    const frame = $.NSMakeRect(100, 100, 400, 640);
    // Titled, closable, resizable, and it does not pull the focus away from the game.
    const panel = $.NSPanel.alloc.initWithContentRectStyleMaskBackingDefer(frame, 1 | 2 | 8 | 128, 2, false);
    panel.title = 'Glint Shorts';
    panel.level = 1000;
    panel.hidesOnDeactivate = false;
    panel.releasedWhenClosed = false;
    // On every desktop, above fullscreen apps and next to every app in Stage Manager. It stays where it is when macOS
    // slides the other windows away, for example after a click on the wallpaper.
    panel.collectionBehavior = 1 | 16 | 64 | 256 | (1 << 18);

    const config = $.WKWebViewConfiguration.alloc.init;
    config.mediaTypesRequiringUserActionForPlayback = 0;
    // There is only one window, so links that want a new one open here.
    config.userContentController.addUserScript($.WKUserScript.alloc.initWithSourceInjectionTimeForMainFrameOnly(
        'window.open = u => { if (u) location.href = u; return window; };', 0, true));
    // Notices the end of a video. Shorts start over by themselves, so a jump from the end to the start counts too.
    // The page title carries the news to this script, which then presses the arrow key.
    config.userContentController.addUserScript($.WKUserScript.alloc.initWithSourceInjectionTimeForMainFrameOnly(`(() => {
        window.glintAuto = 0;
        const last = new WeakMap();
        const wait = {until: 0};
        const over = () => {
            if (Date.now() < wait.until) return;
            wait.until = Date.now() + 2500;
            window.glintAuto++;
            document.title = '${ENDED}' + document.title.replaceAll('${ENDED}', '');
            setTimeout(() => { document.title = document.title.replaceAll('${ENDED}', ''); }, 700);
        };
        document.addEventListener('ended', e => { if (e.target.tagName === 'VIDEO') over(); }, true);
        setInterval(() => {
            for (const v of document.querySelectorAll('video')) {
                const before = last.get(v);
                if (before && before.length > 1 && before.time > before.length - 1.2 && v.currentTime < 1) over();
                last.set(v, {time: v.currentTime, length: v.duration});
            }
        }, 150);
    })();`, 1, true));
    const web = $.WKWebView.alloc.initWithFrameConfiguration(frame, config);
    web.customUserAgent = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Safari/605.1.15';
    web.allowsBackForwardNavigationGestures = true;
    panel.contentView = web;
    web.loadRequest($.NSURLRequest.requestWithURL($.NSURL.URLWithString(address)));
    panel.orderFrontRegardless;
    panel.makeFirstResponder(web);

    const keys = { DOWN: [125, 0xF701], UP: [126, 0xF700], SPACE: [49, 32], K: [40, 107], M: [46, 109] };
    function press(name) {
        const [code, char] = keys[name];
        const text = String.fromCharCode(char);
        panel.makeFirstResponder(web);
        for (const type of [10, 11]) { // down, up
            const event = $.NSEvent.keyEventWithTypeLocationModifierFlagsTimestampWindowNumberContextCharactersCharactersIgnoringModifiersIsARepeatKeyCode(
                type, $.NSMakePoint(0, 0), char > 0xF000 ? 0xA00000 : 0, $.NSProcessInfo.processInfo.systemUptime,
                panel.windowNumber, $(), text, text, false, code);
            if (type === 10) web.keyDown(event); else web.keyUp(event);
        }
    }

    let auto = false;
    let ended = false;
    function autoScroll() {
        const title = ObjC.unwrap(web.title) || '';
        const now = title.includes(ENDED);
        if (now && !ended && auto) press('DOWN');
        ended = now;
    }

    // Keeps a window completely on the screen that shows most of it.
    function fit(x, y, w, h) {
        const screens = $.NSScreen.screens;
        let best = null;
        for (let i = 0; i < Number(screens.count); i++) {
            const s = screens.objectAtIndex(i).visibleFrame;
            const wide = Math.min(x + w, s.origin.x + s.size.width) - Math.max(x, s.origin.x);
            const high = Math.min(y + h, s.origin.y + s.size.height) - Math.max(y, s.origin.y);
            // Negative means that it is next to this screen; then the nearest one wins.
            const score = wide > 0 && high > 0 ? wide * high : Math.min(wide, 0) + Math.min(high, 0);
            if (!best || score > best.score) best = { score, s };
        }
        const s = best.s;
        w = Math.min(w, s.size.width);
        h = Math.min(h, s.size.height);
        return $.NSMakeRect(Math.max(s.origin.x, Math.min(x, s.origin.x + s.size.width - w)),
            Math.max(s.origin.y, Math.min(y, s.origin.y + s.size.height - h)), w, h);
    }

    // After moving a screen, or dragging it away by accident.
    function comeBack() {
        if (Number($.NSEvent.pressedMouseButtons) !== 0) return;
        const f = panel.frame;
        const good = fit(f.origin.x, f.origin.y, f.size.width, f.size.height);
        if (Math.abs(good.origin.x - f.origin.x) > f.size.width * 0.3 || Math.abs(good.origin.y - f.origin.y) > f.size.height * 0.3) {
            panel.setFrameDisplay(good, true);
        }
    }

    let done = 0;
    let quit = false;
    function commands() {
        const text = ObjC.unwrap($.NSString.stringWithContentsOfFileEncodingError(commandFile, 4, null)) || '';
        const lines = text.split('\n').slice(0, -1); // the last part may not be complete yet
        for (; done < lines.length; done++) {
            const [name, ...rest] = lines[done].split(' ');
            if (name === 'QUIT') quit = true;
            else if (name === 'KEY') press(rest[0]);
            else if (name === 'AUTO') auto = rest[0] === '1';
            else if (name === 'PLACE') {
                // The game counts from the top of the main screen, macOS from the bottom.
                const [x, y, w, h] = rest.map(Number);
                const total = $.NSScreen.screens.objectAtIndex(0).frame.size.height;
                panel.setFrameDisplay(fit(x, total - y - h, w, h), true);
                panel.orderFrontRegardless;
            }
        }
    }

    // How often you asked to go back to the game.
    let returns = 0;
    function backToGame() {
        returns++;
        state();
        try {
            const game = $.NSRunningApplication.runningApplicationWithProcessIdentifier(parent);
            if (!game.isNil()) game.activateWithOptions(2);
        } catch (e) { }
    }

    function state() {
        const f = panel.frame;
        const total = $.NSScreen.screens.objectAtIndex(0).frame.size.height;
        const text = [f.origin.x, total - f.origin.y - f.size.height, f.size.width, f.size.height].join(' ')
            + '\n' + ObjC.unwrap(web.title) + '\n' + returns;
        $(text).writeToFileAtomicallyEncodingError(stateFile, true, 4, null);
    }

    const shortcuts = { v: 'paste:', c: 'copy:', x: 'cut:', a: 'selectAll:' };
    // All kinds of events. $.NSUIntegerMax does not exist here and would match none.
    const everything = Math.pow(2, 40) - 1;
    app.finishLaunching;
    let ticks = 0;
    while (!quit && panel.isVisible && $.getppid() === parent) {
        const event = app.nextEventMatchingMaskUntilDateInModeDequeue(everything,
            $.NSDate.dateWithTimeIntervalSinceNow(0.04), $.NSDefaultRunLoopMode, true);
        if (event && !event.isNil()) {
            // These numbers arrive as text.
            const type = Number(event.type);
            const flags = Number(event.modifierFlags);
            // There is no menu bar, so copy and paste are handled here (for logging in).
            const action = type === 10 && (flags & 0x100000)
                && shortcuts[ObjC.unwrap(event.charactersIgnoringModifiers)];
            // Otherwise the first click would only select the window.
            try { if (type === 1 && !panel.isKeyWindow) panel.makeKeyWindow; } catch (e) { }
            if (action) app.sendActionToFrom(action, $(), $());
            else if (type === 12 && Number(event.keyCode) === 61 && (flags & 0x80000)) backToGame(); // right Option
            else app.sendEvent(event);
        }
        if (++ticks % 2 === 0) { commands(); autoScroll(); }
        if (ticks % 25 === 0) comeBack();
        if (ticks % 15 === 0) state();
    }
    panel.close;
}
