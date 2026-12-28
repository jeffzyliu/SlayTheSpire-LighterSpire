package lighterspire;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireRawPatch;
import java.util.concurrent.locks.LockSupport;
import javassist.CtBehavior;
import org.lwjgl.opengl.Display;

/** LWJGL spins for the last millisecond or more before a frame is due. This sleeps instead. */
@SpirePatch(clz = Display.class, method = "sync")
public final class QuietWait {
    private static final long SPIN_NANOS = 100000;
    private static long next = System.nanoTime();

    @SpireRawPatch
    public static void raw(CtBehavior sync) throws Exception {
        if (Switches.QUIET_WAIT.on) sync.insertBefore("{ lighterspire.QuietWait.sync($1); return; }");
    }

    public static void sync(int fps) {
        if (fps <= 0) return;
        // macOS ends a sleep late, by up to about half its length
        for (long left; (left = next - System.nanoTime()) > SPIN_NANOS;) LockSupport.parkNanos(left / 2);
        while (System.nanoTime() - next < 0) Thread.yield();
        next = Math.max(next + 1000000000L / fps, System.nanoTime());
    }
}
