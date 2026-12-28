package lighterspire;

/**
 * Prints the switches of a fresh start on the system named in the argument. Java itself cannot start with a wrong os.name.
 *
 * mvn package
 * javac -cp "target/classes:lib/*" -d target/tests tests/DefaultsTest.java
 * LOCALAPPDATA=target/empty-home java -Duser.home=target/empty-home -cp "target/tests:target/classes:lib/*" lighterspire.DefaultsTest "Windows 11"
 */
public final class DefaultsTest {
    public static void main(String[] args) {
        System.setProperty("os.name", args[0]);
        System.out.println(args[0] + ": " + Switches.describe());
    }
}
