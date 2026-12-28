package lighterspire;

import com.evacipated.cardcrawl.modthespire.lib.ConfigUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/** Prints the switches of a start with SETTINGS in the file, or without a file. Arguments: SYSTEM [SETTINGS] */
public final class SwitchesTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("os.name", args[0]); // Java itself cannot start with a wrong one
        System.setErr(System.out);
        Path file = Paths.get(ConfigUtils.CONFIG_DIR, "LighterSpire", "switches.properties");
        if (args.length > 1) {
            Files.createDirectories(file.getParent());
            Files.write(file, args[1].getBytes(StandardCharsets.ISO_8859_1), StandardOpenOption.CREATE_NEW); // never a player's file
        }
        System.out.println(args[0] + ": " + Switches.describe());
    }
}
