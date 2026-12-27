# JS bridge는 WebView에서 이름으로 호출되므로 난독화 대상에서 제외
-keepclassmembers class com.pickle.karaoke.* {
    @android.webkit.JavascriptInterface <methods>;
}
