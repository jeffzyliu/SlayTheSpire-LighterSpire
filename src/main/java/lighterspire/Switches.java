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

    Switches(String key, String label, boolean normal) {
        this.key = key;
        this.label = label;
        this.normal = normal;
        SpireConfig f = Holder.FILE;
        String forced = System.getProperty("lighterspire." + key); // for the tests
        on = forced != null ? Boolean.parseBoolean(forced) : f != null && f.has(key) ? f.getBool(key) : normal;
    }

    private static final class Holder {
        static final SpireConfig FILE = open();

        private static SpireConfig open() {
            try {
                return new SpireConfig("LighterSpire", "switches");
            } catch (IOException e) {
                System.err.println("lighterspire: cannot read the switches, " + e);
                return null;
            }
        }
    }

    /** What the file says now, which can differ from {@link #on} until the next start. */
    boolean chosen() {
        return Holder.FILE != null && Holder.FILE.has(key) ? Holder.FILE.getBool(key) : on;
    }

    void choose(boolean value) {
        if (Holder.FILE == null) return;
        Holder.FILE.setBool(key, value);
        write();
    }

    static void save() {
        if (Holder.FILE == null) return;
        for (Switches s : values()) if (!Holder.FILE.has(s.key)) Holder.FILE.setBool(s.key, s.normal);
        write();
    }

    private static void write() {
        try {
            Holder.FILE.save();
        } catch (IOException e) {
            System.err.println("lighterspire: cannot save the switches, " + e);
        }
    }

    static String describe() {
        StringBuilder text = new StringBuilder();
        for (Switches s : values()) text.append(s.key).append(s.on ? " on  " : " off  ");
        return text.toString().trim();
    }
}
