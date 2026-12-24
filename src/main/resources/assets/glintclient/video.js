// A small video window for Glint Client on a Mac. It floats above the game, also in fullscreen. Run by osascript.
// Arguments: address, file with commands, file for the state. The game adds one command per line to the first file.
ObjC.import('Cocoa');
ObjC.import('WebKit');
ObjC.bindFunction('getppid', ['int', []]);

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
    panel.collectionBehavior = 1 | 256; // on every desktop and above fullscreen apps

    const config = $.WKWebViewConfiguration.alloc.init;
    config.mediaTypesRequiringUserActionForPlayback = 0;
    // There is only one window, so links that want a new one open here.
    config.userContentController.addUserScript($.WKUserScript.alloc.initWithSourceInjectionTimeForMainFrameOnly(
        'window.open = u => { if (u) location.href = u; return window; };', 0, true));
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

    // Puts a click in the same queue that real clicks arrive in; used by the test.
    function click(x, y) {
        for (const type of [1, 2]) { // down, up
            app.postEventAtStart($.NSEvent.mouseEventWithTypeLocationModifierFlagsTimestampWindowNumberContextEventNumberClickCountPressure(
                type, $.NSMakePoint(x, y), 0, $.NSProcessInfo.processInfo.systemUptime, panel.windowNumber, $(), 0, 1, 1), false);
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
            else if (name === 'CLICK') click(Number(rest[0]), Number(rest[1]));
            else if (name === 'PLACE') {
                // The game counts from the top of the main screen, macOS from the bottom.
                const [x, y, w, h] = rest.map(Number);
                const total = $.NSScreen.screens.objectAtIndex(0).frame.size.height;
                panel.setFrameDisplay($.NSMakeRect(x, total - y - h, w, h), true);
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
    // All kinds of events. $.NSUIntegerMax does not survive the trip through JavaScript numbers and would match none.
    const everything = Math.pow(2, 40) - 1;
    app.finishLaunching;
    let ticks = 0;
    while (!quit && panel.isVisible && $.getppid() === parent) {
        const event = app.nextEventMatchingMaskUntilDateInModeDequeue(everything,
            $.NSDate.dateWithTimeIntervalSinceNow(0.04), $.NSDefaultRunLoopMode, true);
        if (!event.isNil()) {
            // There is no menu bar, so copy and paste are handled here (for logging in).
            const action = event.type === 10 && (event.modifierFlags & 0x100000)
                && shortcuts[ObjC.unwrap(event.charactersIgnoringModifiers)];
            // Otherwise the first click would only select the window.
            try { if (event.type === 1 && !panel.isKeyWindow) panel.makeKeyWindow; } catch (e) { }
            if (action) app.sendActionToFrom(action, $(), $());
            else if (event.type === 12 && event.keyCode === 61 && (event.modifierFlags & 0x80000)) backToGame(); // right Option
            else app.sendEvent(event);
        }
        if (++ticks % 2 === 0) commands();
        if (ticks % 15 === 0) state();
    }
    panel.close;
}
