# Focus Release ProGuard / R8 Rules
# Keep Android entry points and custom XML views referenced by name.
-keep public class * extends android.app.Application
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep public class com.example.focus.ui.view.** {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep pure data models (JSON field names & reflective safety)
-keep class com.example.focus.model.** { *; }
-keep class com.example.focus.engine.ScheduleBlock { *; }
-keep class com.example.focus.engine.RuleModel { *; }
-keep class com.example.focus.engine.SubscriptionEngine$SubscriptionState { *; }

# Keep AndroidX / Material / org.json cleanly
-dontwarn org.json.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep stack trace line numbers readable for crash reports
-keepattributes SourceFile,LineNumberTable
