# Custom views are inflated by name from XML layouts, so keep their constructors.
-keep public class com.studamic.app.ui.BarChartView {
    public <init>(...);
}
-keep public class com.studamic.app.ui.HeatmapView {
    public <init>(...);
}
-keep public class com.studamic.app.ui.RingProgressView {
    public <init>(...);
}

# Components the system instantiates from the manifest.
-keep class com.studamic.app.timer.TimerService { *; }
-keep class com.studamic.app.blocker.AppBlockerService { *; }
-keep class com.studamic.app.blocker.OverlayActivity { *; }

# Strip every Log call from our code and from the libraries.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
}
