# The code is public, and a crash report has to be readable: class and function names stay.
# The line numbers need the map that every release brings along: retrace <map> <report>
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The Convex library calls its native part through JNA, which finds everything by name. It brings no rules of its own.
-keep class com.sun.jna.** { *; }
-keep class dev.convex.android.** { *; }
-dontwarn java.awt.**

# When the Convex library can't read an answer, it logs it, and there may be a message in it.
-assumenosideeffects class android.util.Log {
    public static int e(...);
    public static int w(...);
    public static int i(...);
    public static int d(...);
    public static int v(...);
}
