# The libraries used by the app ship their own rules.
# These keep readable line numbers in Play Console crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Optional TLS providers that OkHttp looks up at runtime.
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
