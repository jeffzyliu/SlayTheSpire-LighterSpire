package lighterspire;

import com.evacipated.cardcrawl.modthespire.Loader;
import com.evacipated.cardcrawl.modthespire.lib.SpireInitializer;

@SpireInitializer
public final class LighterSpire {
    public static void initialize() {
        Switches.save();
        System.out.println("lighterspire: switches " + Switches.describe());
        if (Loader.isModLoaded("basemod")) SettingsPage.add();
    }
}
