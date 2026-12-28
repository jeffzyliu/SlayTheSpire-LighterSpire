package lighterspire;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.backends.lwjgl.audio.OpenALSound;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtConstructor;
import javassist.CtMethod;

/** Applies the patches to the real classes of libGDX and LWJGL, and runs those without a window. tests/ci.sh starts it. */
public final class PatchCheck {
    public static void main(String[] args) throws Exception {
        int before = 0, after = 0;
        for (int seed = 0; seed < 300; seed++) {
            List<?> plain = draw(seed, false), patched = draw(seed, true);
            before += (Integer) plain.get(0);
            after += (Integer) patched.get(0);
            for (int i = 1; i < Math.max(plain.size(), patched.size()); i++) {
                if (i >= plain.size() || i >= patched.size() || !plain.get(i).equals(patched.get(i)))
                    throw new AssertionError("seed " + seed + ": sprite " + i + " differs");
            }
        }
        if (after * 2 > before) throw new AssertionError(after + " draw calls instead of " + before);
        System.out.println("OK: Fewer Draws draws the same sprites with " + after + " draw calls instead of " + before);

        checkWait();
        OpenALSound.class.getDeclaredMethod("setup", byte[].class, int.class, int.class);
        System.out.println("OK: libGDX has the method that Sound Ahead calls");
    }

    /** Loads the classes as they are in the pool, with the patches. */
    private static final class Changed extends ClassLoader {
        private final ClassPool pool;

        Changed(ClassPool pool) {
            super(PatchCheck.class.getClassLoader().getParent());
            this.pool = pool;
        }

        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            try {
                byte[] code = pool.get(name).toBytecode();
                return defineClass(name, code, 0, code.length);
            } catch (Exception e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }

    /** The number of draw calls, then what each sprite was drawn with. */
    private static List<?> draw(int seed, boolean patched) throws Exception {
        ClassPool pool = new ClassPool(true);
        // these three talk to the graphics card
        CtClass mesh = pool.get("com.badlogic.gdx.graphics.Mesh");
        for (CtConstructor c : mesh.getDeclaredConstructors()) c.setBody("super();");
        mesh.getDeclaredMethod("setIndices", new CtClass[] {pool.get("short[]")}).setBody("return this;");
        mesh.getDeclaredMethod("getIndicesBuffer").setBody("return lighterspire.PatchCheck.Script.INDICES;");
        mesh.getDeclaredMethod("setVertices", pool.get(new String[] {"float[]", "int", "int"}))
                .setBody("{ lighterspire.PatchCheck.Script.vertices = java.util.Arrays.copyOfRange($1, $2, $2 + $3); return this; }");
        mesh.getDeclaredMethod("render", pool.get(new String[] {"com.badlogic.gdx.graphics.glutils.ShaderProgram", "int", "int", "int"}))
                .setBody("lighterspire.PatchCheck.Script.rendered($1);");
        CtClass shader = pool.get("com.badlogic.gdx.graphics.glutils.ShaderProgram");
        for (CtConstructor c : shader.getDeclaredConstructors()) c.setBody("super();");
        for (CtMethod m : shader.getDeclaredMethods())
            if (m.getName().matches("begin|end|setUniform.*") && m.getReturnType() == CtClass.voidType) m.setBody("{}");
        CtClass texture = pool.get("com.badlogic.gdx.graphics.Texture");
        for (String size : new String[] {"getWidth", "getHeight"}) texture.getDeclaredMethod(size).setBody("return 64;");
        CtClass glTexture = pool.get("com.badlogic.gdx.graphics.GLTexture");
        glTexture.getDeclaredMethod("bind", new CtClass[0]).setBody("lighterspire.PatchCheck.Script.texture = this;");

        CtClass batch = pool.get("com.badlogic.gdx.graphics.g2d.SpriteBatch");
        batch.getDeclaredMethod("setupMatrices").setBody("{}"); // native, too
        if (patched) FewerDraws.raw(batch.getDeclaredMethod("setBlendFunction"));
        Class<?> script = new Changed(pool).loadClass("lighterspire.PatchCheck$Script");
        Method run = script.getDeclaredMethod("run", int.class);
        run.setAccessible(true);
        return (List<?>) run.invoke(null, seed);
    }

    /** Lives in the class loader with the changed classes. */
    public static final class Script {
        public static final ShortBuffer INDICES = ShortBuffer.allocate(6000);
        public static float[] vertices;
        public static Object texture;
        private static final List<Object> seen = new ArrayList<Object>();
        private static String blend = "never set";
        private static boolean blending;
        private static int calls;

        public static void rendered(ShaderProgram shader) {
            calls++;
            for (int i = 0; i < vertices.length; i += 20)
                seen.add((blending ? blend : "no blending") + " " + textures.indexOf(texture)
                        + " " + shaders.indexOf(shader) + " " + Arrays.toString(Arrays.copyOfRange(vertices, i, i + 20)));
        }

        private static final List<Object> textures = new ArrayList<Object>(), shaders = new ArrayList<Object>();

        static List<Object> run(int seed) throws Exception {
            Gdx.graphics = proxy(Graphics.class);
            Gdx.gl = Gdx.gl20 = proxy(GL20.class);
            java.lang.reflect.Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
            f.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) f.get(null);
            for (int i = 0; i < 2; i++) textures.add(unsafe.allocateInstance(Texture.class));
            for (int i = 0; i < 2; i++) shaders.add(unsafe.allocateInstance(ShaderProgram.class));

            Random random = new Random(seed);
            int[] functions = {GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA, -1};
            SpriteBatch batch = new SpriteBatch(100, (ShaderProgram) shaders.get(0));
            batch.begin();
            for (int i = 0; i < 400; i++) {
                int kind = random.nextInt(100);
                if (kind < 60) { // as the effects of the game do it
                    batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                    batch.draw((Texture) textures.get(0), i, seed, 10, 10);
                    batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                } else if (kind < 75) batch.setBlendFunction(functions[random.nextInt(8) == 0 ? 3 : 0], functions[1 + random.nextInt(2)]);
                else if (kind < 90) batch.draw((Texture) textures.get(random.nextInt(12) == 0 ? 1 : 0), i, seed, 10, 10);
                else if (kind < 92) batch.setColor(random.nextFloat(), 1, 1, 1);
                else if (kind < 94) seen.add("asked: " + batch.getBlendSrcFunc() + " " + batch.getBlendDstFunc());
                else if (kind < 95) batch.disableBlending();
                else if (kind < 97) batch.enableBlending();
                else if (kind < 98) batch.flush();
                else if (kind < 99) batch.setShader((ShaderProgram) shaders.get(random.nextInt(2)));
                else {
                    batch.end();
                    batch.begin();
                }
            }
            batch.end();

            // an answer may come before or after the sprites that wait, so the answers go to the end
            List<Object> result = new ArrayList<Object>(), answers = new ArrayList<Object>();
            result.add(calls);
            for (Object o : seen) (o.toString().startsWith("asked") ? answers : result).add(o);
            result.addAll(answers);
            return result;
        }

        private static <T> T proxy(Class<T> type) {
            return type.cast(Proxy.newProxyInstance(Script.class.getClassLoader(), new Class<?>[] {type}, new InvocationHandler() {
                @Override public Object invoke(Object p, Method m, Object[] a) {
                    if (m.getName().equals("glBlendFunc")) blend = a[0] + "," + a[1];
                    if (m.getName().equals("glEnable") && a[0].equals(GL20.GL_BLEND)) blending = true;
                    if (m.getName().equals("glDisable") && a[0].equals(GL20.GL_BLEND)) blending = false;
                    if (m.getReturnType() == int.class) return 100;
                    return m.getReturnType() == boolean.class ? (Object) false : null;
                }
            }));
        }
    }

    private static void checkWait() throws Exception {
        ClassPool pool = new ClassPool(true);
        CtClass display = pool.get("org.lwjgl.opengl.Display");
        display.getClassInitializer().setBody("{}"); // it loads the native library
        QuietWait.raw(display.getDeclaredMethod("sync"));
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
