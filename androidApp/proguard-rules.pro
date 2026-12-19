-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.velor.**$$serializer { *; }
-keepclassmembers class app.velor.** {
    *** Companion;
}
-keepclasseswithmembers class app.velor.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
-keepclassmembers class io.ktor.** {
    volatile <fields>;
}

-keep class dev.gitlive.firebase.** { *; }
-dontwarn dev.gitlive.firebase.**

-keep class dev.brewkits.kmpworkmanager.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

-keepnames class * extends java.lang.Throwable
