package lighterspire;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.vfx.AbstractGameEffect;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javassist.CannotCompileException;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtConstructor;
import javassist.CtMethod;
import javassist.expr.ExprEditor;
import javassist.expr.MethodCall;

/** Runs the real SpriteBatch without a window, with and without Fewer Draws. */
public final class DrawsTest {
    public static void main(String[] args) throws Exception {
        PrintStream out = System.out;
        System.setOut(new PrintStream(new ByteArrayOutputStream())); // each seed loads the mod again, which then says that it works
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
        out.println("OK: Fewer Draws draws the same sprites with " + after + " draw calls instead of " + before);
    }

    /** The number of draw calls, then what each sprite was drawn with. */
    private static List<?> draw(int seed, boolean patched) throws Exception {
        ClassPool pool = new ClassPool(true);
        // these three talk to the graphics card
        CtClass mesh = pool.get("com.badlogic.gdx.graphics.Mesh");
        for (CtConstructor c : mesh.getDeclaredConstructors()) c.setBody("super();");
        mesh.getDeclaredMethod("setIndices", new CtClass[] {pool.get("short[]")}).setBody("return this;");
        mesh.getDeclaredMethod("getIndicesBuffer").setBody("return lighterspire.DrawsTest.Script.INDICES;");
        mesh.getDeclaredMethod("setVertices", pool.get(new String[] {"float[]", "int", "int"}))
                .setBody("{ lighterspire.DrawsTest.Script.vertices = java.util.Arrays.copyOfRange($1, $2, $2 + $3); return this; }");
        mesh.getDeclaredMethod("render", pool.get(new String[] {"com.badlogic.gdx.graphics.glutils.ShaderProgram", "int", "int", "int"}))
                .setBody("lighterspire.DrawsTest.Script.rendered($1);");
        CtClass shader = pool.get("com.badlogic.gdx.graphics.glutils.ShaderProgram");
        for (CtConstructor c : shader.getDeclaredConstructors()) c.setBody("super();");
        for (CtMethod m : shader.getDeclaredMethods())
            if (m.getName().matches("begin|end|setUniform.*") && m.getReturnType() == CtClass.voidType) m.setBody("{}");
        CtClass texture = pool.get("com.badlogic.gdx.graphics.Texture");
        for (String size : new String[] {"getWidth", "getHeight"}) texture.getDeclaredMethod(size).setBody("return 64;");
        CtClass glTexture = pool.get("com.badlogic.gdx.graphics.GLTexture");
        glTexture.getDeclaredMethod("bind", new CtClass[0]).setBody("lighterspire.DrawsTest.Script.texture = this;");

        CtClass batch = pool.get("com.badlogic.gdx.graphics.g2d.SpriteBatch");
        batch.getDeclaredMethod("setupMatrices").setBody("{}"); // native, too

        CtMethod setBlendFunction = batch.getDeclaredMethod("setBlendFunction");
        setBlendFunction.insertBefore("lighterspire.DrawsTest.Script.prefixes++;"); // the patches of another mod
        setBlendFunction.insertAfter("lighterspire.DrawsTest.Script.postfixes++;");
        CtMethod card = pool.get("com.megacrit.cardcrawl.cards.AbstractCard").getDeclaredMethod("render");
        card.setBody("lighterspire.DrawsTest.Script.modDraws($1);");
        pool.getAndRename("lighterspire.DrawsTest$Effect", "com.megacrit.cardcrawl.vfx.Effect");
        CtMethod dungeon = pool.get("com.megacrit.cardcrawl.dungeons.AbstractDungeon").getDeclaredMethod("render");
        beforeCalls(dungeon, AbstractCard.class, "lighterspire.DrawsTest.Script.modPatch();"); // ModTheSpire puts raw patches after these
        if (patched) {
            FewerDraws.BlendChanges.Raw(setBlendFunction);
            FewerDraws.Effects.Raw(dungeon);
            FewerDraws.Cards.Raw(card);
        }
        beforeCalls(dungeon, AbstractGameEffect.class, "lighterspire.DrawsTest.Script.effects++;"); // the raw patch of a later mod

        Class<?> script = new Changed(pool).loadClass("lighterspire.DrawsTest$Script");
        Method run = script.getDeclaredMethod("run", int.class);
        run.setAccessible(true);
        return (List<?>) run.invoke(null, seed);
    }

    private static void beforeCalls(CtMethod method, Class<?> type, String code) throws CannotCompileException {
        method.instrument(new ExprEditor() {
            @Override public void edit(MethodCall call) throws CannotCompileException {
                if (call.getClassName().equals(type.getName())) call.replace("{ " + code + " $_ = $proceed($$); }");
            }
        });
    }

    /** Gets a name in the package of the game, because Fewer Draws goes by that. */
    public static final class Effect extends AbstractGameEffect {
        @Override public void render(SpriteBatch batch) {
            Script.gameDraws(batch);
            if (Script.random.nextInt(20) == 0) AbstractDungeon.other.render(batch);
            Script.gameDraws(batch);
        }
    }

    public static final class ModEffect extends AbstractGameEffect {
        @Override public void render(SpriteBatch batch) {
            Script.modDraws(batch);
        }
    }

    /** Lives in the class loader with the changed classes. */
    public static final class Script {
        public static final ShortBuffer INDICES = ShortBuffer.allocate(6000);
        public static float[] vertices;
        public static Object texture;
        public static int prefixes, postfixes, effects;
        private static final List<Object> seen = new ArrayList<Object>();
        private static String blend = "never set", mask = "never set";
        private static boolean blending;
        private static int calls, sprites;
        public static Random random;
        private static SpriteBatch batch;

        public static void rendered(ShaderProgram shader) {
            calls++;
            for (int i = 0; i < vertices.length; i += 20)
                seen.add(mask + " " + (blending ? blend : "no blending") + " " + textures.indexOf(texture)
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

            random = new Random(seed);
            batch = new SpriteBatch(100, (ShaderProgram) shaders.get(0));
            AbstractDungeon dungeon = new AbstractDungeon();
            batch.begin();
            for (int frame = 0; frame < 10; frame++) {
                AbstractDungeon.effectList.clear();
                for (int i = 0; i < 20; i++) AbstractDungeon.effectList.add(random.nextInt(10) == 0 ? new ModEffect() : gameEffect());
                dungeon.render(batch);
                gameDraws(batch);
            }
            batch.end();

            // an answer may come before or after the sprites that wait, so the answers go to the end
            List<Object> result = new ArrayList<Object>(), answers = new ArrayList<Object>();
            result.add(calls);
            for (Object o : seen) (o.toString().startsWith("asked") ? answers : result).add(o);
            result.addAll(answers);
            result.add("other mods ran " + prefixes + ", " + postfixes + " and " + effects + " times");
            return result;
        }

        /** ModTheSpire lets a patch leave out the parameters that it does not need. */
        public static void modPatch() {
            modDraws(batch);
        }

        private static AbstractGameEffect gameEffect() throws Exception {
            return (AbstractGameEffect) Class.forName("com.megacrit.cardcrawl.vfx.Effect").getDeclaredConstructor().newInstance();
        }

        private static void draw(SpriteBatch batch, int texture) {
            batch.draw((Texture) textures.get(texture), sprites++, 0, 10, 10);
        }

        public static void gameDraws(SpriteBatch batch) {
            int[] functions = {GL20.GL_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA, -1};
            for (int i = random.nextInt(6); i >= 0; i--) {
                int kind = random.nextInt(100);
                if (kind < 60) { // as most effects do it
                    batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
                    draw(batch, 0);
                    batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                } else if (kind < 75) batch.setBlendFunction(functions[random.nextInt(8) == 0 ? 3 : 0], functions[1 + random.nextInt(2)]);
                else if (kind < 90) draw(batch, random.nextInt(12) == 0 ? 1 : 0);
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
            // two changes, of which one is always new: without the mod, nothing is left to draw after them
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        /** Calls OpenGL where a mod can, because libGDX without this mod has nothing left to draw there. */
        public static void modDraws(SpriteBatch batch) {
            Gdx.gl20.glColorMask(false, false, false, random.nextBoolean());
            batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ZERO);
            draw(batch, 0);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            Gdx.gl20.glColorMask(true, true, true, random.nextBoolean());
            draw(batch, 0);

            batch.setBlendFunction(-1, -1);
            Gdx.gl20.glBlendFuncSeparate(GL20.GL_ZERO, GL20.GL_ONE, GL20.GL_ONE, random.nextInt(2));
            draw(batch, 0);
            batch.flush();
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        private static <T> T proxy(Class<T> type) {
            return type.cast(Proxy.newProxyInstance(Script.class.getClassLoader(), new Class<?>[] {type}, new InvocationHandler() {
                @Override public Object invoke(Object p, Method m, Object[] a) {
                    if (m.getName().startsWith("glBlendFunc")) blend = Arrays.toString(a);
                    if (m.getName().equals("glColorMask")) mask = Arrays.toString(a);
                    if (m.getName().equals("glEnable") && a[0].equals(GL20.GL_BLEND)) blending = true;
                    if (m.getName().equals("glDisable") && a[0].equals(GL20.GL_BLEND)) blending = false;
                    if (m.getReturnType() == int.class) return 100;
                    return m.getReturnType() == boolean.class ? (Object) false : null;
                }
            }));
        }
    }
}
