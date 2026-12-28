package lighterspire;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;
import java.util.Arrays;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtField;
import javassist.CtMethod;

/**
 * Runs Quiet Wait without a window. The fastest of many samples counts: a wait that is always late is late in each of them,
 * but other work of the computer is not in each.
 */
public final class WaitTest {
    private static final int FPS = 100, SAMPLES = 31, FRAMES = 3;
    private static final int OVERDUE = 2; // the wait returns at once for so many frames after a pause

    public static void main(String[] args) throws Exception {
        Method sync = patchedDisplay().getMethod("sync", int.class);
        double[] millis = new double[SAMPLES];
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long start = threads.getCurrentThreadCpuTime();
        for (int i = 0; i < SAMPLES; i++) millis[i] = play(sync);
        long busy = threads.getCurrentThreadCpuTime() - start;

        double fastest = Arrays.stream(millis).min().getAsDouble(), due = 1000.0 * FRAMES / FPS;
        if (Math.abs(fastest - due) > 0.5) throw new AssertionError(FRAMES + " frames take " + fastest + " ms, not " + due);
        double busyPercent = busy / 1e4 / Arrays.stream(millis).sum();
        if (busyPercent > 25) throw new AssertionError("Quiet Wait is busy " + busyPercent + "% of the time");
        if (sync.getDeclaringClass().getField("postfixes").getInt(null) != SAMPLES * (OVERDUE + FRAMES))
            throw new AssertionError("the patch of another mod does not run");
        System.out.printf("OK: %d frames take %.2f ms with Quiet Wait, which is busy %.0f%% of the time%n", FRAMES, fastest, busyPercent);
    }

    private static Class<?> patchedDisplay() throws Exception {
        ClassPool pool = new ClassPool(true);
        CtClass display = pool.get("org.lwjgl.opengl.Display");
        display.getClassInitializer().setBody("{}"); // it loads the native library
        display.addField(CtField.make("public static int postfixes;", display));
        CtMethod sync = display.getDeclaredMethod("sync");
        sync.insertAfter("postfixes++;"); // the patch of another mod
        QuietWait.Raw(sync);
        return new Changed(pool).loadClass("org.lwjgl.opengl.Display");
    }

    /** Milliseconds for the frames after a pause. Without one, a wait that is always late by the same time would not show. */
    private static double play(Method sync) throws Exception {
        Thread.sleep(2 * 1000 / FPS);
        long start = System.nanoTime();
        for (int i = 0; i < OVERDUE + FRAMES; i++) sync.invoke(null, FPS);
        return (System.nanoTime() - start) / 1e6;
    }
}
