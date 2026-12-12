# yt-dlp / ffmpeg / Jackson are reflection-heavy; R8 is disabled for the release build,
# this file only exists so the reference in build.gradle.kts resolves.
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
