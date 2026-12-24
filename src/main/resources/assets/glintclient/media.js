// Tells Glint Client which song is playing on a Mac. Run by osascript; one JSON line per update.
// First choice is asking the Spotify app. If macOS does not allow that, the system's "now playing" info is used.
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

    function fromSystem() {
        const app = own(() => center.localNowPlayingPlayerPath.client.bundleIdentifier) || '';
        if (source !== 'any' && !app.toLowerCase().includes(source)) return null;
        const item = center.localNowPlayingItem;
        const info = item && item.nowPlayingInfo;
        const get = key => own(() => info.valueForKey('kMRMediaRemoteNowPlayingInfo' + key));
        const title = get('Title');
        if (!title) return null;
        const playing = (get('PlaybackRate') || 0) > 0;
        let position = get('ElapsedTime') || 0;
        const stamp = get('Timestamp');
        if (playing && stamp) position += (Date.now() - new Date(stamp).getTime()) / 1000;
        return { title: title, artist: get('Artist') || '', playing: playing, position: position,
            duration: get('Duration') || 0, artUrl: '' };
    }

    let direct = source === 'spotify';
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
                        position: spotify.playerPosition(), duration: track.duration() / 1000, artUrl: track.artworkUrl() || '' };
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
