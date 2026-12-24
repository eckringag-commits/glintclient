package nl.glintclient;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientSoundEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

/** Only loaded by Simple Voice Chat, so Glint Client also works without that mod. */
public final class VoicePlugin implements VoicechatPlugin {
    /** 20 milliseconds, the size that voice chat works with. */
    private static final int FRAME = SoundFile.RATE / 50;
    /** Loudest sample that really left for the server; used by the automatic test. */
    public static volatile int loudestSent;

    @Override
    public String getPluginId() {
        return "glintclient";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        Sounds.pluginLoaded = true;
        registration.registerEvent(MergeClientSoundEvent.class, event -> {
            short[] frame = Sounds.nextFrame(FRAME);
            if (frame != null) event.mergeAudio(frame);
        });
        registration.registerEvent(ClientSoundEvent.class, event -> {
            for (short s : event.getRawAudio()) loudestSent = Math.max(loudestSent, Math.abs((int) s));
        }, -100);
    }
}
