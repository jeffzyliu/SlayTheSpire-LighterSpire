package lighterspire;

import basemod.BaseMod;
import basemod.ModLabel;
import basemod.ModLabeledToggleButton;
import basemod.ModPanel;
import basemod.interfaces.PostInitializeSubscriber;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;

/** Loaded only when BaseMod is there. */
final class SettingsPage implements PostInitializeSubscriber {
    static void add() {
        BaseMod.subscribe(new SettingsPage());
    }

    @Override public void receivePostInitialize() {
        ModPanel page = new ModPanel();
        float y = 700;
        for (Switches s : Switches.values()) {
            page.addUIElement(new ModLabeledToggleButton(s.label, 350, y, Settings.CREAM_COLOR, FontHelper.charDescFont,
                    s.chosen(), page, label -> { }, button -> s.choose(button.enabled)));
            y -= 50;
        }
        page.addUIElement(new ModLabel("A change applies when the game starts again.", 350, y - 10, Settings.CREAM_COLOR,
                FontHelper.charDescFont, page, label -> { }));
        BaseMod.registerModBadge(badge(), "Lighter Spire", "", "The same game with less work for the Mac or PC.", page);
    }

    private static Texture badge() {
        Pixmap p = new Pixmap(32, 32, Pixmap.Format.RGBA8888);
        p.setColor(new Color(0x2f7f6fff));
        p.fillCircle(16, 16, 15);
        p.setColor(Color.WHITE);
        p.fillTriangle(18, 4, 9, 18, 16, 18);
        p.fillTriangle(14, 28, 23, 14, 16, 14);
        Texture t = new Texture(p);
        p.dispose();
        return t;
    }
}
