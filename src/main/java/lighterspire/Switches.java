package lighterspire;

import com.evacipated.cardcrawl.modthespire.lib.SpireConfig;
import java.io.IOException;

/** One switch for each part. They are read before the game's classes load, so a change applies at the next start. */
enum Switches {
    FEWER_DRAWS("fewerDraws", "Fewer Draws: draw effects together", true),
    // Java on Windows rounds the short sleeps of Quiet Wait to whole milliseconds
    QUIET_WAIT("quietWait", "Quiet Wait: sleep until the next frame instead of spinning", System.getProperty("os.name").startsWith("Mac")),
    SOUND_AHEAD("soundAhead", "Sound Ahead: decode sounds before they play", true);

    final String key, label;
    final boolean on;
    private final boolean normal;
    private boolean worked;

    Switches(String key, String label, boolean normal) {
        this.key = key;
        this.label = label;
        this.normal = normal;
        String forced = System.getProperty("lighterspire." + key); // for the tests
        on = forced != null ? Boolean.parseBoolean(forced) : chosen();

        if (inFile() && !isValid(text()))
            System.err.println("lighterspire: " + key + " in the settings file is neither true nor false, so it is " + normal);
    }

    private static final class Holder {
        static final SpireConfig FILE = open();

        private static SpireConfig open() {
            try {
                return new SpireConfig("LighterSpire", "switches");
            } catch (IOException | IllegalArgumentException e) { // the second: a broken escape in the file
                System.err.println("lighterspire: cannot read the switches, " + e);
                return null;
            }
        }
    }

    /** What the file says now, which can differ from {@link #on} until the next start. */
    boolean chosen() {
        return inFile() && isValid(text()) ? Boolean.parseBoolean(text()) : normal;
    }

    private boolean inFile() {
        return Holder.FILE != null && Holder.FILE.has(key);
    }

    private String text() {
        return Holder.FILE.getString(key).trim();
    }

    private static boolean isValid(String text) {
        return text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false");
    }

    void choose(boolean value) {
        if (Holder.FILE == null) {
            System.err.println("lighterspire: cannot save " + key + ", delete or repair LighterSpire/switches.properties first");
            return;
        }
        Holder.FILE.setBool(key, value);
        write();
    }

    static void save() {
        if (Holder.FILE == null) return;
        for (Switches s : values()) if (!s.inFile()) Holder.FILE.setBool(s.key, s.normal);
        write();
    }

    private static void write() {
        try {
            Holder.FILE.save();
        } catch (IOException e) {
            System.err.println("lighterspire: cannot save the switches, " + e);
        }
    }

    /** Each part calls this from the place it was patched into, so the log shows what is really in the game. */
    void works() {
        if (worked) return;
        worked = true;
        System.out.println("lighterspire: " + key + " works");
    }

    static String describe() {
        StringBuilder text = new StringBuilder();
        for (Switches s : values()) text.append(s.key).append(s.on ? " on  " : " off  ");
        return text.toString().trim();
    }
}
