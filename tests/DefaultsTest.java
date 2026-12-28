package lighterspire;

/**
 * Prints the switches of a fresh start on the system named in the argument. Java itself cannot start with a wrong os.name.
 * tests/ci.sh starts it.
 */
public final class DefaultsTest {
    public static void main(String[] args) {
        System.setProperty("os.name", args[0]);
        System.out.println(args[0] + ": " + Switches.describe());
    }
}
