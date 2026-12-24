// Tells Glint Client which song is playing on a Mac. Run by osascript; one JSON line per update.
// Sources: "spotify" is the Spotify app, "auto" is the app or else whatever plays, such as Spotify in a browser.
// The app is asked directly. Everything else comes from the system's "now playing" info.
ObjC.import('Foundation');

function run(args) {
    const source = args[0] || 'spotify';
    const out = $.NSFileHandle.fileHandleWithStandardOutput;
    const send = data => out.writeData($(JSON.stringify(data) + '\n').dataUsingEncoding($.NSUTF8StringEncoding));
    const own = f => { try { return ObjC.deepUnwrap(f()); } catch (e) { return undefined; } };

    let center = null;
    try {
        $.NSBundle.bundleWithPath('/System/Library/PrivateFrameworks/MediaRemote.framework/').load;
        center = $.NSClassFromString('MRNowPlayingRequest');
    } catch (e) { }

    let lastSong = '';
    let artTries = 0;

    function fromSystem() {
        const app = own(() => center.localNowPlayingPlayerPath.client.bundleIdentifier) || '';
        if (source === 'spotify' && !app.toLowerCase().includes(source)) return null;
        const item = center.localNowPlayingItem;
        const info = item && item.nowPlayingInfo;
        const get = key => own(() => info.valueForKey('kMRMediaRemoteNowPlayingInfo' + key));
        const title = get('Title');
        if (!title) return null;
        const playing = (get('PlaybackRate') || 0) > 0;
        let position = get('ElapsedTime') || 0;
        const stamp = get('Timestamp');
        if (playing && stamp) position += (Date.now() - new Date(stamp).getTime()) / 1000;
        const data = { title: title, artist: get('Artist') || '', playing: playing, position: position,
            duration: get('Duration') || 0, from: app || 'unknown' };
        const song = data.title + '|' + data.artist;
        if (song !== lastSong) {
            lastSong = song;
            artTries = 20;
            data.art = '';
        }
        // The cover can arrive later than the title.
        if (artTries > 0) {
            artTries--;
            try {
                const image = info.valueForKey('kMRMediaRemoteNowPlayingInfoArtworkData');
                const text = image.isNil() ? '' : ObjC.unwrap(image.base64EncodedStringWithOptions(0));
                if (text) { data.art = text; artTries = 0; }
            } catch (e) { }
        }
        return data;
    }

    let direct = source !== 'any';
    let refused = false;
    let spotify = null;
    while (true) {
        let data = null;
        if (direct) {
            try {
                // "running" does not start the app.
                spotify = spotify || Application('com.spotify.client');
                if (spotify.running() && spotify.playerState() !== 'stopped') {
                    const track = spotify.currentTrack;
                    data = { title: track.name(), artist: track.artist(), playing: spotify.playerState() === 'playing',
                        position: spotify.playerPosition(), duration: track.duration() / 1000, artUrl: track.artworkUrl() || '', from: 'app' };
                    lastSong = '';
                }
            } catch (e) {
                spotify = null;
                if (e.errorNumber === -1743 || e.errorNumber === -1744) { direct = false; refused = true; }
            }
        }
        if (!data) { try { data = fromSystem(); } catch (e) { } }
        if (data) send(data);
        else send(refused ? { none: true, hint: 'Allow Spotify in System Settings > Privacy > Automation' } : { none: true });
        delay(0.5);
    }
}
