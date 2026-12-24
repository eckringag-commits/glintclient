ObjC.import('Cocoa'); ObjC.import('WebKit'); ObjC.import('CoreGraphics');
function run() {
  const log = m => console.log('[diag] ' + m);
  const tryIt = (n, f) => { try { const r = f(); log(n + ' -> ' + r); return r; } catch (e) { log(n + ' THROWS ' + e); } };
  const app = $.NSApplication.sharedApplication; app.setActivationPolicy(1);
  log('os ' + ObjC.unwrap($.NSProcessInfo.processInfo.operatingSystemVersionString));
  const frame = $.NSMakeRect(100, 200, 400, 500);
  const panel = $.NSPanel.alloc.initWithContentRectStyleMaskBackingDefer(frame, 1|2|8|128, 2, false);
  panel.level = 1000; panel.hidesOnDeactivate = false; panel.releasedWhenClosed = false;
  const web = $.WKWebView.alloc.initWithFrameConfiguration(frame, $.WKWebViewConfiguration.alloc.init);
  panel.contentView = web;
  web.loadRequest($.NSURLRequest.requestWithURL($.NSURL.URLWithString('http://127.0.0.1:8765/')));
  panel.orderFrontRegardless; panel.makeFirstResponder(web);
  tryIt('finishLaunching', () => app.finishLaunching);
  const H = $.NSScreen.screens.objectAtIndex(0).frame.size.height;
  const masks = { max: $.NSUIntegerMax, pow40: Math.pow(2,40)-1, any: $.NSEventMaskAny, low32: 0xFFFFFFFF, minus1: -1, str: '18446744073709551615' };
  log('mask values ' + JSON.stringify(masks) + ' ' + typeof $.NSUIntegerMax);
  function pump(sec, mask, send) {
    const seen = {}; let errors = 0, last = '';
    const end = Date.now() + sec * 1000;
    while (Date.now() < end) {
      try {
        const e = app.nextEventMatchingMaskUntilDateInModeDequeue(mask, $.NSDate.dateWithTimeIntervalSinceNow(0.04), $.NSDefaultRunLoopMode, true);
        if (e.isNil()) continue;
        const key = typeof e.type + ':' + e.type; seen[key] = (seen[key]||0)+1;
        if (send !== false) app.sendEvent(e);
      } catch (x) { errors++; last = '' + x; }
    }
    return JSON.stringify(seen) + (errors ? ' errors ' + errors + ' ' + last : '');
  }
  const title = () => ObjC.unwrap(web.title) + ' key=' + panel.isKeyWindow + ' active=' + app.isActive;
  tryIt('load', () => pump(5, masks.pow40) + ' | ' + title());
  const ev = (type, x, y) => $.NSEvent.mouseEventWithTypeLocationModifierFlagsTimestampWindowNumberContextEventNumberClickCountPressure(type, $.NSMakePoint(x, y), 0, $.NSProcessInfo.processInfo.systemUptime, panel.windowNumber, $(), 0, 1, 1);
  tryIt('make event', () => { const e = ev(1, 200, 250); return e.isNil() + ' type ' + e.type + ' win ' + e.windowNumber + ' loc ' + e.locationInWindow.x; });
  for (const n of Object.keys(masks)) tryIt('posted, mask ' + n, () => { app.postEventAtStart(ev(1,200,250), false); app.postEventAtStart(ev(2,200,250), false); return pump(1.5, masks[n]) + ' | ' + title(); });
  const cg = (x, y) => { for (const t of [5,1,2]) { $.CGEventPost(0, $.CGEventCreateMouseEvent(null, t, { x: x, y: y }, 0)); delay(0.05); } };
  tryIt('ax trusted', () => { ObjC.import('ApplicationServices'); return $.AXIsProcessTrusted(); });
  for (const n of ['max','pow40','any']) tryIt('real click, mask ' + n, () => { cg(300, H - 450); return pump(2, masks[n]) + ' | ' + title(); });
  tryIt('makeKeyWindow', () => { panel.makeKeyWindow; return pump(0.5, masks.pow40) + ' | ' + title(); });
  tryIt('real click after key', () => { cg(300, H - 450); return pump(2, masks.pow40) + ' | ' + title(); });
  tryIt('panel.sendEvent', () => { panel.sendEvent(ev(1,200,250)); panel.sendEvent(ev(2,200,250)); return pump(1.5, masks.pow40) + ' | ' + title(); });
  tryIt('web.mouseDown', () => { web.mouseDown(ev(1,200,250)); web.mouseUp(ev(2,200,250)); return pump(1.5, masks.pow40) + ' | ' + title(); });
  // app.run with a timer
  let ticks = 0;
  tryIt('subclass', () => { ObjC.registerSubclass({ name: 'GlintTick', methods: { 'tick:': { types: ['void', ['id']], implementation: t => { ticks++; if (ticks === 5) cg(300, H - 450); if (ticks > 40) { app.stop($()); app.postEventAtStart($.NSEvent.otherEventWithTypeLocationModifierFlagsTimestampWindowNumberContextSubtypeData1Data2(15, $.NSMakePoint(0,0), 0, 0, 0, $(), 0, 0, 0), true); } } } } }); return 'ok'; });
  tryIt('app.run', () => { const o = $.GlintTick.alloc.init; $.NSTimer.scheduledTimerWithTimeIntervalTargetSelectorUserInfoRepeats(0.05, o, 'tick:', $(), true); app.run; return 'ticks ' + ticks + ' | ' + title(); });
  tryIt('activate', () => { app.activateIgnoringOtherApps(true); return pump(1, masks.pow40) + ' | ' + title(); });
}
