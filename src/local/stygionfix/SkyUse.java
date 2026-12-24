package local.stygionfix;

/** Remembers when a Skyweave surface last read the sky texture; it is kept up to date for two seconds after that. */
public final class SkyUse {
    private static boolean made;
    private static long last;
    public static void mark() { made = true; last = System.nanoTime(); }
    public static boolean needed() { return !made || System.nanoTime() - last < 2_000_000_000L; }
}
