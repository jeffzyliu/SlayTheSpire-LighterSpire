package lighterspire;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireRawPatch;
import javassist.CtBehavior;
import javassist.CtClass;
import javassist.CtField;
import javassist.CtMethod;

/**
 * SpriteBatch draws what it holds at every change of the blend function. Effects change it before and after each sprite,
 * so each sprite becomes a draw call. This keeps a change waiting until something is drawn with it.
 */
@SpirePatch(clz = SpriteBatch.class, method = "setBlendFunction")
public final class FewerDraws {
    @SpireRawPatch
    public static void raw(CtBehavior setBlendFunction) throws Exception {
        if (!Switches.FEWER_DRAWS.on) return;
        CtClass c = setBlendFunction.getDeclaringClass();
        c.addField(CtField.make("private boolean blendWaits;", c));
        c.addField(CtField.make("private int nextSrc;", c));
        c.addField(CtField.make("private int nextDst;", c));
        ((CtMethod) setBlendFunction).setBody("{"
                + "if ($1 == blendSrcFunc && $2 == blendDstFunc) { blendWaits = false; return; }"
                + "if (idx == 0) { blendWaits = false; blendSrcFunc = $1; blendDstFunc = $2; return; }"
                + "blendWaits = true; nextSrc = $1; nextDst = $2; }");
        c.getDeclaredMethod("flush").insertAfter(
                "if (blendWaits) { blendWaits = false; blendSrcFunc = nextSrc; blendDstFunc = nextDst; }");
        c.getDeclaredMethod("getBlendSrcFunc").insertBefore("if (blendWaits) return nextSrc;");
        c.getDeclaredMethod("getBlendDstFunc").insertBefore("if (blendWaits) return nextDst;");
        for (CtMethod m : c.getDeclaredMethods("draw")) m.insertBefore("if (blendWaits) flush();");
    }
}
