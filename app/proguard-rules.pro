# ---- PdfBox-Android: tham chiếu các lớp tùy chọn không có trên Android
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**
-dontwarn java.awt.**
-dontwarn org.apache.commons.logging.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }

# ---- Enum được lưu theo tên trong Room / DataStore: không đổi tên khi tối ưu
-keep enum com.vigo.docs.** { *; }

# ---- Không ghi log debug trong bản release
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
