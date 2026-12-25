# Gson reads these classes by field name; keep them and their generic signatures.
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class com.kazetsumi.app.engine.EngineMessage { *; }
-keep class com.kazetsumi.app.engine.EngineManifest { *; }
-keep class com.kazetsumi.app.engine.EngineUpdater$* { *; }
-keep class com.kazetsumi.app.net.DohAnswer { *; }
-keep class com.kazetsumi.app.net.DohRecord { *; }
-keep class com.kazetsumi.app.library.LibraryFile { *; }
-keep class com.kazetsumi.app.library.LibraryManga { *; }
-keep class com.kazetsumi.app.library.LibraryChapter { *; }
-keep class com.kazetsumi.app.library.ChapterUpdate { *; }
-keep class com.kazetsumi.app.library.BackupFile { *; }
-keep class com.kazetsumi.app.library.RecentFile { *; }
-keep class com.kazetsumi.app.library.RecentManga { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# WorkManager instantiates workers by class name.
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# The source pack is compiled against these names and loaded at run time, so R8 may neither
# rename nor drop anything it can use: the source API, and the libraries the pack calls into.
-keep class com.kazetsumi.source.api.** { *; }
-keep class com.kazetsumi.sources.** { *; }
-keep class kotlin.** { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.google.gson.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
