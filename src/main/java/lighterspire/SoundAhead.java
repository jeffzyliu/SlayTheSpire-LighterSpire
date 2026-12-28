package lighterspire;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.backends.lwjgl.audio.OggInputStream;
import com.badlogic.gdx.backends.lwjgl.audio.OpenALAudio;
import com.badlogic.gdx.backends.lwjgl.audio.OpenALSound;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.megacrit.cardcrawl.audio.Sfx;
import com.megacrit.cardcrawl.audio.SoundMaster;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;

/**
 * The game decodes a sound when it plays it for the first time, inside a frame. This mod decodes the sounds on a thread
 * of its own after the start. OpenAL and the fields of the game are touched on the main thread only.
 */
public final class SoundAhead extends Thread {
    private static final String[] FIRST = {"AMBIANCE_BOTTOM", "AMBIANCE_CITY", "AMBIANCE_BEYOND"};
    private static final int MAX_SOUND_BYTES = 1000000;
    private static final int MAX_TOTAL_BYTES = 160000000;
    private static final int SOUNDS_PER_FRAME = 4;

    private final Field url = field(Sfx.class, "url");
    private final Field sound = field(Sfx.class, "sound");
    private final Method setup;
    private final Set<Sfx> effects = new LinkedHashSet<Sfx>();
    private final Semaphore waiting = new Semaphore(SOUNDS_PER_FRAME);
    private final OpenALAudio audio;
    private int loaded, total, late;

    @SpirePatch(clz = CardCrawlGame.class, method = "create")
    public static final class AfterCreate {
        public static void Postfix(CardCrawlGame game) {
            if (!Switches.SOUND_AHEAD.on) return;
            try {
                if (CardCrawlGame.sound != null && Gdx.audio instanceof OpenALAudio) new SoundAhead().start();
            } catch (Exception e) {
                System.err.println("lighterspire: Sound Ahead is off, " + e);
            }
        }
    }

    private SoundAhead() throws Exception {
        super("lighterspire sounds");
        setDaemon(true);
        setPriority(MIN_PRIORITY);
        audio = (OpenALAudio) Gdx.audio;
        setup = OpenALSound.class.getDeclaredMethod("setup", byte[].class, int.class, int.class);
        setup.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Sfx> map = (Map<String, Sfx>) field(SoundMaster.class, "map").get(CardCrawlGame.sound);
        for (String name : FIRST) if (map.containsKey(name)) effects.add(map.get(name));
        effects.addAll(map.values());
    }

    private static Field field(Class<?> type, String name) {
        try {
            Field f = type.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public void run() {
        long start = System.nanoTime();
        int position = 0;
        for (Sfx effect : effects) {
            try {
                prepare(effect, position++ < FIRST.length);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                System.err.println("lighterspire: skipped a sound, " + e);
            }
        }
        waiting.acquireUninterruptibly(SOUNDS_PER_FRAME);
        System.out.println("lighterspire: " + loaded + " of " + effects.size() + " sounds, " + total / 1000000 + " MB, "
                + late + " already played, " + (System.nanoTime() - start) / 1000000 + " ms");
    }

    private void prepare(final Sfx effect, boolean anySize) throws Exception {
        String path = (String) url.get(effect);
        if (path == null || !path.toLowerCase().endsWith(".ogg")) return;
        byte[] file = Gdx.files.internal(path).readBytes();
        long size = decodedSize(file);
        if (size > MAX_SOUND_BYTES && !anySize || total + size > MAX_TOTAL_BYTES) return;
        final Decoded decoded = decode(file);
        total += decoded.samples.length;
        waiting.acquire();
        Gdx.app.postRunnable(new Runnable() {
            @Override public void run() {
                try {
                    if (sound.get(effect) != null) {
                        late++;
                        return;
                    }
                    OpenALSound s = new OpenALSound(audio);
                    setup.invoke(s, decoded.samples, decoded.channels, decoded.rate);
                    sound.set(effect, s);
                    loaded++;
                } catch (Exception e) {
                    System.err.println("lighterspire: could not load a sound, " + e);
                } finally {
                    waiting.release();
                }
            }
        });
    }

    static final class Decoded {
        final byte[] samples;
        final int channels, rate;

        Decoded(byte[] samples, int channels, int rate) {
            this.samples = samples;
            this.channels = channels;
            this.rate = rate;
        }
    }

    static Decoded decode(byte[] file) {
        OggInputStream in = new OggInputStream(new ByteArrayInputStream(file));
        ByteArrayOutputStream out = new ByteArrayOutputStream((int) decodedSize(file) + 4096);
        byte[] part = new byte[2048];
        while (!in.atEnd()) {
            int n = in.read(part);
            if (n == -1) break;
            out.write(part, 0, n);
        }
        return new Decoded(out.toByteArray(), in.getChannels(), in.getSampleRate());
    }

    /** Bytes of 16-bit samples, from the sample count in the last Ogg page. */
    private static long decodedSize(byte[] f) {
        int channels = 0;
        for (int i = 0; i < 100 && i + 11 < f.length; i++) {
            if (f[i] == 1 && f[i + 1] == 'v' && f[i + 2] == 'o' && f[i + 3] == 'r') { channels = f[i + 11]; break; }
        }
        for (int i = f.length - 14; i >= 0; i--) {
            if (f[i] != 'O' || f[i + 1] != 'g' || f[i + 2] != 'g' || f[i + 3] != 'S') continue;
            long samples = 0;
            for (int k = 7; k >= 0; k--) samples = samples << 8 | f[i + 6 + k] & 0xff;
            return samples * channels * 2;
        }
        throw new IllegalArgumentException("not an Ogg file");
    }
}
