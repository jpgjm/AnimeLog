# R8 full mode. kotlinx.serialization, Ktor, Coil and Compose ship their own consumer rules.
# Ktor's OkHttp engine refers to optional JVM classes that don't exist on Android.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
