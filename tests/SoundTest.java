package lighterspire;

import com.badlogic.gdx.backends.lwjgl.audio.Ogg;
import com.badlogic.gdx.backends.lwjgl.audio.OpenALAudio;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeMap;
import javassist.ClassPool;

/**
 * Decodes the files in the arguments as Sound Ahead does, and compares them with what the game would give to OpenAL.
 * Only verify.sh runs it, not GitHub: it needs the sounds of the game, and the decoder that the game contains.
 */
public final class SoundTest {
    public static byte[] samples;
    public static int channels, rate;

    public static void main(String[] args) throws Exception {
        ClassPool pool = new ClassPool(true);
        pool.get("com.badlogic.gdx.backends.lwjgl.audio.OpenALSound")
                .getDeclaredMethod("setup", pool.get(new String[] {"byte[]", "int", "int"}))
                .setBody("{ lighterspire.SoundTest.samples = $1; lighterspire.SoundTest.channels = $2; lighterspire.SoundTest.rate = $3; }");
        Method compare = new Changed(pool).loadClass("lighterspire.SoundTest").getDeclaredMethod("compare", String[].class);
        compare.invoke(null, (Object) args);
    }

    public static void compare(String[] paths) throws Exception {
        Field unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        OpenALAudio audio = (OpenALAudio) ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(OpenALAudio.class);

        Map<Integer, Integer> filesByChannels = new TreeMap<Integer, Integer>();
        for (String path : paths) {
            FileHandle file = new FileHandle(path);
            new Ogg.Sound(audio, file);
            SoundAhead.Decoded ahead = SoundAhead.decode(file.readBytes());
            if (ahead.channels != channels || ahead.rate != rate || !Arrays.equals(ahead.samples, samples))
                throw new AssertionError("Sound Ahead decodes another sound than the game: " + path);
            filesByChannels.merge(channels, 1, Integer::sum);
        }
        if (!filesByChannels.keySet().equals(new HashSet<Integer>(Arrays.asList(1, 2))))
            throw new AssertionError("needs mono and stereo files, not " + filesByChannels);
        System.out.println("OK: Sound Ahead decodes as the game does, " + filesByChannels.get(1) + " mono and " + filesByChannels.get(2) + " stereo sounds");
    }
}
