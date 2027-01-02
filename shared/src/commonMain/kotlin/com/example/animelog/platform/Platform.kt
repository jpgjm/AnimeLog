package com.example.animelog.platform

/** OS, version and model, for the start-up log and the settings screen. */
expect fun platformDescription(): String

/** Forwards a log line to the platform's own log (Logcat / stdout). */
expect fun platformLog(level: String, tag: String, message: String)

/** Short platform name used in the User-Agent header ("Android" / "iOS" / "JVM"). */
expect val platformName: String
