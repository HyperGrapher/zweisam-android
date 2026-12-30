# The code is public, and a crash report has to be readable: class and function names stay.
# The line numbers need the map that every release brings along: retrace <map> <report>
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
