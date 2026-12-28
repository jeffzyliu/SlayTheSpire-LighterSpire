package lighterspire;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;
import java.util.Arrays;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtField;
import javassist.CtMethod;

/** Runs the wait of LWJGL and Quiet Wait in turn, without a window, so that other work of the computer makes both late. */
public final class WaitTest {
    private static final int FPS = 100, SAMPLES = 31, FRAMES = 3;
    private static final int OVERDUE = 2; // both waits return at once for so many frames after a pause

    public static void main(String[] args) throws Exception {
        Method lwjgl = display(false).getMethod("sync", int.class), quiet = display(true).getMethod("sync", int.class);
        double[] lwjglMillis = new double[SAMPLES], quietMillis = new double[SAMPLES];
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long busy = 0;
        for (int i = 0; i < SAMPLES; i++) {
            lwjglMillis[i] = play(lwjgl);
            long start = threads.getCurrentThreadCpuTime();
            quietMillis[i] = play(quiet);
            busy += threads.getCurrentThreadCpuTime() - start;
        }

        double lwjglMedian = median(lwjglMillis), quietMedian = median(quietMillis);
        if (Math.abs(quietMedian - lwjglMedian) > 0.5)
            throw new AssertionError(FRAMES + " frames take " + quietMedian + " ms with Quiet Wait and " + lwjglMedian + " ms without");
        double busyPercent = busy / 1e4 / Arrays.stream(quietMillis).sum();
        if (busyPercent > 25) throw new AssertionError("Quiet Wait is busy " + busyPercent + "% of the time");
        if (quiet.getDeclaringClass().getField("postfixes").getInt(null) != SAMPLES * (OVERDUE + FRAMES))
            throw new AssertionError("the patch of another mod does not run");
        System.out.printf("OK: %d frames take %.2f ms with Quiet Wait and %.2f ms without, and Quiet Wait is busy %.0f%% of the time%n",
                FRAMES, quietMedian, lwjglMedian, busyPercent);
    }

    private static Class<?> display(boolean patched) throws Exception {
        ClassPool pool = new ClassPool(true);
        CtClass display = pool.get("org.lwjgl.opengl.Display");
        display.getClassInitializer().setBody("{}"); // it loads the native library
        pool.get("org.lwjgl.opengl.Sync").getDeclaredMethod("getTime").setBody("return System.nanoTime();"); // native, too
        display.addField(CtField.make("public static int postfixes;", display));
        CtMethod sync = display.getDeclaredMethod("sync");
        sync.insertAfter("postfixes++;"); // the patch of another mod
        if (patched) QuietWait.Raw(sync);
        return new Changed(pool).loadClass("org.lwjgl.opengl.Display");
    }

    /** Milliseconds for the frames after a pause. Without one, a wait that is always late by the same time would not show. */
    private static double play(Method sync) throws Exception {
        Thread.sleep(2 * 1000 / FPS);
        long start = System.nanoTime();
        for (int i = 0; i < OVERDUE + FRAMES; i++) sync.invoke(null, FPS);
        return (System.nanoTime() - start) / 1e6;
    }

    private static double median(double[] values) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }
}
