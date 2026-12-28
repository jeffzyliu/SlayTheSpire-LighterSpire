package lighterspire;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.vfx.AbstractGameEffect;
import javassist.CannotCompileException;
import javassist.CtBehavior;
import javassist.CtClass;
import javassist.CtField;
import javassist.CtMethod;
import javassist.expr.ExprEditor;
import javassist.expr.FieldAccess;
import javassist.expr.MethodCall;

/**
 * SpriteBatch draws what it holds at every change of the blend function. Effects change it before and after each sprite,
 * so each sprite becomes a draw call. This keeps a change waiting until something is drawn with it.
 * Other mods may call OpenGL right after a change, and need the sprites drawn by then. So changes wait only in the effects
 * of the game. Code of a mod inside such an effect can still run too early: a card that calls OpenGL before super.render, or a
 * patch in the effect or in what it draws with, such as FontHelper.
 */
public final class FewerDraws {
    /** The batch that the game draws its effects with, or null while it draws something else. */
    private static SpriteBatch effects;

    public static void beforeEffect(AbstractGameEffect effect, SpriteBatch batch) {
        if (effect.getClass().getName().startsWith("com.megacrit.cardcrawl.")) effects = batch;
        else endEffects();
    }

    public static void endEffects() {
        if (effects == null) return;
        SpriteBatch batch = effects;
        effects = null;
        batch.flush();
    }

    public static boolean mayWait(SpriteBatch batch) {
        return batch == effects;
    }

    public static void changeWaits() {
        Switches.FEWER_DRAWS.works();
    }

    @SpirePatch(clz = SpriteBatch.class, method = "setBlendFunction")
    public static final class BlendChanges {
        public static void Raw(CtBehavior setBlendFunction) throws Exception {
            if (!Switches.FEWER_DRAWS.on) return;
            CtClass batch = setBlendFunction.getDeclaringClass();
            batch.addField(CtField.make("private boolean blendWaits;", batch));
            batch.addField(CtField.make("private int heldSrcFunc;", batch));
            batch.addField(CtField.make("private int heldDstFunc;", batch));

            setBlendFunction.instrument(new ExprEditor() {
                @Override public void edit(MethodCall call) throws CannotCompileException {
                    if (!call.getMethodName().equals("flush")) return;
                    call.replace("if (idx == 0 || !lighterspire.FewerDraws.mayWait(this)) $_ = $proceed($$);"
                            + "else if (!blendWaits) {"
                            + "blendWaits = true; heldSrcFunc = blendSrcFunc; heldDstFunc = blendDstFunc;"
                            + "lighterspire.FewerDraws.changeWaits(); }");
                }
            });
            CtMethod flush = batch.getDeclaredMethod("flush");
            flush.instrument(new ExprEditor() {
                @Override public void edit(FieldAccess field) throws CannotCompileException {
                    String name = field.getFieldName();
                    if (name.equals("blendSrcFunc")) field.replace("$_ = blendWaits ? heldSrcFunc : $proceed();");
                    else if (name.equals("blendDstFunc")) field.replace("$_ = blendWaits ? heldDstFunc : $proceed();");
                }
            });
            flush.insertAfter("blendWaits = false;");
            for (CtMethod draw : batch.getDeclaredMethods("draw"))
                draw.insertBefore("if (blendWaits) {"
                        + "if (heldSrcFunc == blendSrcFunc && heldDstFunc == blendDstFunc) blendWaits = false; else flush(); }");
        }
    }

    @SpirePatch(clz = AbstractDungeon.class, method = "render")
    public static final class Effects {
        public static void Raw(CtBehavior render) throws Exception {
            if (!Switches.FEWER_DRAWS.on) return;
            render.instrument(new ExprEditor() {
                @Override public void edit(MethodCall call) throws CannotCompileException {
                    if (call.getClassName().equals(AbstractGameEffect.class.getName()) && call.getMethodName().equals("render"))
                        call.replace("{ lighterspire.FewerDraws.beforeEffect($0, $1); $_ = $proceed($$); }");
                    else if (!call.getClassName().startsWith("java."))
                        call.replace("{ lighterspire.FewerDraws.endEffects(); $_ = $proceed($$); }");
                }
            });
        }
    }

    /** Effects draw cards, and mods draw on cards. */
    @SpirePatch(clz = AbstractCard.class, method = "render", paramtypez = {SpriteBatch.class})
    public static final class Cards {
        public static void Raw(CtBehavior render) throws Exception {
            if (Switches.FEWER_DRAWS.on) render.insertBefore("lighterspire.FewerDraws.endEffects();");
        }
    }
}
