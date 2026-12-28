package lighterspire;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;
import javassist.ClassPool;
import javassist.CtClass;

/** Runs the wait of LWJGL without a window, with Quiet Wait. */
public final class WaitTest {
    public static void main(String[] args) throws Exception {
        ClassPool pool = new ClassPool(true);
        CtClass display = pool.get("org.lwjgl.opengl.Display");
        display.getClassInitializer().setBody("{}"); // it loads the native library
        QuietWait.Raw(display.getDeclaredMethod("sync"));
        Method sync = new Changed(pool).loadClass("org.lwjgl.opengl.Display").getMethod("sync", int.class);

        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        sync.invoke(null, 50);
        long start = System.nanoTime(), cpu = threads.getCurrentThreadCpuTime();
        for (int i = 0; i < 50; i++) sync.invoke(null, 50);
        double seconds = (System.nanoTime() - start) / 1e9, busy = (threads.getCurrentThreadCpuTime() - cpu) / 1e9;
        // wide limits: a computer with other work wakes a thread late
        if (seconds < 0.97 || seconds > 1.5) throw new AssertionError("50 frames at 50 fps took " + seconds + " s");
        if (busy > seconds / 4) throw new AssertionError("Quiet Wait is busy for " + busy + " of " + seconds + " s");
        System.out.printf("OK: Quiet Wait keeps 50 fps and is busy %.0f%% of the time%n", 100 * busy / seconds);
    }
}