# kotlinx.serialization / Ktor / WorkManager / Glance 均自带 consumer keep 规则，
# 这里只保留项目自身需要的部分。javax.crypto / java.security 是平台类，无需 keep。

-keepattributes RuntimeVisibleAnnotations, AnnotationDefault

# ── kotlinx.serialization：@Serializable 模型的生成序列化器与 Companion.serializer() ──
-keep class com.rzh.valo.data.**$$serializer { *; }
-keepclassmembers class com.rzh.valo.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# 导航返回栈持久化与 Bundle 序列化（EntryKey / Route sealed interface）
-keep class com.rzh.valo.ui.EntryKey, com.rzh.valo.ui.EntryKey$$serializer { *; }
-keep class com.rzh.valo.ui.Route, com.rzh.valo.ui.Route$** { *; }

# ── Ktor / OkHttp 可选依赖（官方建议的 dontwarn） ──
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**

# ── Glance：ActionCallback 按类名反射无参构造实例化 ──
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# ── WorkManager 内嵌 Room：WorkDatabase_Impl 由反射无参构造实例化。
#    Room 的 consumer rule（-keep class * extends RoomDatabase）只保类不保构造函数，
#    R8 full mode 下无参构造会被裁掉，导致 release 包启动即崩 ──
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(...); }
