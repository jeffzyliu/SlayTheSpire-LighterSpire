package lighterspire;

import com.evacipated.cardcrawl.modthespire.Loader;
import com.evacipated.cardcrawl.modthespire.MTSClassLoader;
import com.evacipated.cardcrawl.modthespire.MTSClassPool;
import com.evacipated.cardcrawl.modthespire.Patcher;
import java.io.File;
import java.net.URL;
import javassist.LoaderClassPath;

/** Lets ModTheSpire patch the classes with the mod in the argument. The ModTheSpire of get-libs.sh is the oldest that the mod supports. */
public final class LoaderTest {
    private static final String[] PATCHED = {"com.badlogic.gdx.graphics.g2d.SpriteBatch", "org.lwjgl.opengl.Display",
            "com.megacrit.cardcrawl.core.CardCrawlGame"};

    public static void main(String[] args) throws Exception {
        URL[] mod = {new File(args[0]).toURI().toURL()};
        MTSClassLoader loader = new MTSClassLoader(Loader.class.getResourceAsStream(Loader.COREPATCHES_JAR), mod, LoaderTest.class.getClassLoader());
        MTSClassPool pool = new MTSClassPool(loader);
        pool.insertClassPath(new LoaderClassPath(loader));
        Patcher.injectPatches(loader, pool, Patcher.findPatches(mod));
        Patcher.finalizePatches(loader);

        for (String name : PATCHED) if (!pool.get(name).isModified()) throw new AssertionError("ModTheSpire does not patch " + name);
        System.out.println("OK: ModTheSpire of 2018 applies all patches");
    }
}
