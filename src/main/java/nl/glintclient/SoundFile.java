package nl.glintclient;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Reads a sound file as mono samples at 48000 per second, which is what voice chat uses. */
public final class SoundFile {
    public static final int RATE = 48000;
    private static final int MAX_SECONDS = 180;

    public static boolean supported(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.matches(".*\\.(wav|aiff?|ogg)") || MediaBridge.mac() && n.matches(".*\\.(mp3|m4a|aac|caf|flac|mp4)");
    }

    public static short[] read(Path file) throws IOException, InterruptedException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (Files.size(file) > 60_000_000) throw new IOException("the file is too big");
        if (name.endsWith(".ogg")) return ogg(Files.readAllBytes(file));
        if (!MediaBridge.mac()) return java(file);
        // Every Mac can convert almost any sound by itself.
        Path wav = Files.createTempFile("glint", ".wav");
        try {
            run("/usr/bin/afconvert", "--mix", "-f", "WAVE", "-d", "LEI16@" + RATE, "-c", "1",
                    file.toAbsolutePath().toString(), wav.toString());
            return java(wav);
        } finally {
            Files.deleteIfExists(wav);
        }
    }

    /** Lets the Mac speak a text and saves it as a sound. */
    public static void speak(String text, Path out) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("/usr/bin/say", "-o", out.toAbsolutePath().toString(), "-f", "-")
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        try (var in = p.getOutputStream()) {
            in.write(text.getBytes(StandardCharsets.UTF_8));
        }
        if (!p.waitFor(60, TimeUnit.SECONDS) || p.exitValue() != 0) {
            p.destroy();
            throw new IOException("the Mac could not speak this text");
        }
    }

    private static void run(String... command) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        if (!p.waitFor(60, TimeUnit.SECONDS) || p.exitValue() != 0) {
            p.destroy();
            throw new IOException("this sound cannot be read");
        }
    }

    private static short[] java(Path file) throws IOException {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            AudioFormat f = in.getFormat();
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16, f.getChannels(),
                    f.getChannels() * 2, f.getSampleRate(), false);
            byte[] bytes;
            try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm, in)) {
                bytes = converted.readNBytes((int) (f.getSampleRate() * MAX_SECONDS) * f.getChannels() * 2);
            }
            short[] samples = new short[bytes.length / 2];
            ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
            return mono(samples, f.getChannels(), f.getSampleRate());
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new IOException("this kind of sound file is not supported", e);
        }
    }

    private static short[] ogg(byte[] file) throws IOException {
        ByteBuffer data = MemoryUtil.memAlloc(file.length);
        ShortBuffer out = null;
        long decoder = 0;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            data.put(file).flip();
            IntBuffer error = stack.mallocInt(1);
            decoder = STBVorbis.stb_vorbis_open_memory(data, error, null);
            if (decoder == 0) throw new IOException("this ogg file cannot be read");
            STBVorbisInfo info = STBVorbis.stb_vorbis_get_info(decoder, STBVorbisInfo.malloc(stack));
            int channels = info.channels();
            int rate = info.sample_rate();
            int frames = Math.min(STBVorbis.stb_vorbis_stream_length_in_samples(decoder), rate * MAX_SECONDS);
            out = MemoryUtil.memAllocShort(frames * channels);
            int done = 0;
            while (done < frames) {
                out.position(done * channels);
                int n = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, out);
                if (n == 0) break;
                done += n;
            }
            short[] samples = new short[done * channels];
            out.position(0);
            out.get(samples);
            return mono(samples, channels, rate);
        } finally {
            if (decoder != 0) STBVorbis.stb_vorbis_close(decoder);
            if (out != null) MemoryUtil.memFree(out);
            MemoryUtil.memFree(data);
        }
    }

    private static short[] mono(short[] in, int channels, float rate) {
        int frames = in.length / channels;
        int length = (int) ((long) frames * RATE / (long) rate);
        short[] out = new short[length];
        for (int i = 0; i < length; i++) {
            double at = i * (double) rate / RATE;
            int a = Math.min((int) at, frames - 1);
            int b = Math.min(a + 1, frames - 1);
            double left = 0;
            double right = 0;
            for (int c = 0; c < channels; c++) {
                left += in[a * channels + c];
                right += in[b * channels + c];
            }
            out[i] = (short) Math.round((left + (right - left) * (at - a)) / channels);
        }
        return out;
    }
}
