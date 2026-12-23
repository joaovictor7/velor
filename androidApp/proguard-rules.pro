-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

-keep,includedescriptorclasses class app.velor.**$$serializer { *; }
-keepclassmembers class app.velor.** {
    *** Companion;
}
-keepclasseswithmembers class app.velor.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class dev.gitlive.firebase.** { *; }
-dontwarn dev.gitlive.firebase.**

-keep class dev.brewkits.kmpworkmanager.** { *; }

-keepnames class * extends java.lang.Throwable
