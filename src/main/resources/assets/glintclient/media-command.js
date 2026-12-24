// Sends one command to the music on a Mac: NEXT, PREV or PLAYPAUSE. The second argument is "app" or "system".
ObjC.import('Foundation');

function run(args) {
    const [command, target] = args;
    if (target === 'app') {
        const spotify = Application('com.spotify.client');
        if (command === 'NEXT') spotify.nextTrack();
        else if (command === 'PREV') spotify.previousTrack();
        else spotify.playpause();
        return 'app';
    }
    $.NSBundle.bundleWithPath('/System/Library/PrivateFrameworks/MediaRemote.framework/').load;
    ObjC.bindFunction('MRMediaRemoteSendCommand', ['bool', ['int', 'id']]);
    return 'system ' + $.MRMediaRemoteSendCommand({ PLAYPAUSE: 2, NEXT: 4, PREV: 5 }[command], $());
}
