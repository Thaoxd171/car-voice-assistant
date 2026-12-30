package com.thao.carvoice

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.DisplayMetrics
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Thu thập thông tin kỹ thuật của đầu xe để đọc trên GitHub.
 * KHÔNG thu: số serial, Android ID, tài khoản, Wi-Fi, vị trí, danh bạ.
 */
object DeviceReport {

    /** Các action cần biết app nào đang nhận (nút mic, tìm kiếm, giọng nói, YouTube...). */
    private val ACTIONS_TO_RESOLVE = listOf(
        Intent.ACTION_VOICE_COMMAND,
        "android.intent.action.VOICE_ASSIST",
        Intent.ACTION_ASSIST,
        Intent.ACTION_SEARCH_LONG_PRESS,
        Intent.ACTION_WEB_SEARCH,
        Intent.ACTION_SEARCH,
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
        RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE,
        RecognizerIntent.ACTION_WEB_SEARCH,
        Intent.ACTION_MEDIA_BUTTON,
        "android.media.action.MEDIA_PLAY_FROM_SEARCH",
    )

    fun collect(activity: Activity, trigger: String, triggerIntent: Intent?): JSONObject {
        val pm = activity.packageManager
        val r = JSONObject()
        r.put("reportTime", SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date()))
        r.put("trigger", trigger)
        r.put("triggerIntent", safe { intentJson(triggerIntent) })
        r.put("app", safe { appInfo(activity) })
        r.put("accessibility", safe { accessibilityInfo(activity) })
            .put("eventLog", safe { JSONArray(EventLog.all(activity)) })
        r.put("build", safe { buildInfo() })
        r.put("screen", safe { screenInfo(activity) })
        r.put("locale", safe {
            JSONObject().put("default", Locale.getDefault().toLanguageTag())
                .put("timeZone", TimeZone.getDefault().id)
        })
        r.put("memory", safe { memoryInfo(activity) })
        r.put("intentHandlers", safe { intentHandlers(pm) })
        r.put("voiceSettings", safe { voiceSettings(activity) })
        r.put("speech", safe { speechInfo(activity, pm) })
        r.put("audio", safe { audioInfo(activity) })
        r.put("youtube", safe { youtubeInfo(pm) })
        r.put("installedPackages", safe { installedPackages(pm) })
        r.put("systemFeatures", safe {
            JSONArray(pm.systemAvailableFeatures.mapNotNull { it.name }.sorted())
        })
        return r
    }

    /** Báo cáo nhẹ sau mỗi lần dùng giọng nói: chỉ nhật ký và thông tin nhận giọng nói. */
    fun collectLight(activity: Activity, trigger: String, triggerIntent: Intent?): JSONObject = JSONObject()
        .put("reportTime", SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date()))
        .put("trigger", trigger)
        .put("light", true)
        .put("triggerIntent", safe { intentJson(triggerIntent) })
        .put("app", safe { appInfo(activity) })
        .put("eventLog", safe { JSONArray(EventLog.all(activity)) })
        .put("speech", safe { speechInfo(activity, activity.packageManager) })
        .put("accessibility", safe { accessibilityInfo(activity) })

    /** Báo cáo chỉ có nhật ký, gửi được từ dịch vụ nền (không cần màn hình nào của app đang mở). */
    fun collectEvents(context: Context, trigger: String): JSONObject = JSONObject()
        .put("reportTime", SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date()))
        .put("trigger", trigger)
        .put("light", true)
        .put("app", safe {
            JSONObject().put("versionName", context.packageManager.getPackageInfo(context.packageName, 0).versionName)
        })
        .put("eventLog", safe { JSONArray(EventLog.all(context)) })
        .put("accessibility", safe { accessibilityInfo(context) })

    /** Trợ năng: đã bật trong Cài đặt chưa, và dịch vụ có đang chạy không (hai việc khác nhau). */
    private fun accessibilityInfo(activity: Context): JSONObject = JSONObject()
        .put("enabledInSettings", Accessibility.isEnabled(activity))
        .put("canSelfEnable", Accessibility.canSelfEnable(activity))
        .put("serviceRunning", ScreenControlService.instance != null)

    private fun safe(block: () -> Any?): Any =
        try { block() ?: JSONObject.NULL } catch (t: Throwable) { "ERROR: ${t.javaClass.simpleName}: ${t.message}" }

    private fun intentJson(i: Intent?): Any {
        if (i == null) return JSONObject.NULL
        val extras = JSONObject()
        i.extras?.let { b ->
            for (k in b.keySet()) {
                @Suppress("DEPRECATION")
                extras.put(k, b.get(k)?.toString()?.take(500) ?: "null")
            }
        }
        return JSONObject()
            .put("action", i.action ?: JSONObject.NULL)
            .put("categories", JSONArray(i.categories?.toList() ?: emptyList<String>()))
            .put("data", i.dataString ?: JSONObject.NULL)
            .put("flags", "0x" + Integer.toHexString(i.flags))
            .put("component", i.component?.flattenToShortString() ?: JSONObject.NULL)
            .put("extras", extras)
    }

    private fun appInfo(a: Activity): JSONObject {
        val info = a.packageManager.getPackageInfo(a.packageName, 0)
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return JSONObject().put("versionName", info.versionName).put("versionCode", code)
            .put("referrer", a.referrer?.toString() ?: JSONObject.NULL)
    }

    private fun buildInfo(): JSONObject = JSONObject()
        .put("manufacturer", Build.MANUFACTURER)
        .put("brand", Build.BRAND)
        .put("model", Build.MODEL)
        .put("device", Build.DEVICE)
        .put("product", Build.PRODUCT)
        .put("hardware", Build.HARDWARE)
        .put("board", Build.BOARD)
        .put("display", Build.DISPLAY)
        .put("fingerprint", Build.FINGERPRINT)
        .put("androidRelease", Build.VERSION.RELEASE)
        .put("sdkInt", Build.VERSION.SDK_INT)
        .put("securityPatch", if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "")
        .put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))

    @Suppress("DEPRECATION")
    private fun screenInfo(a: Activity): JSONObject {
        val real = DisplayMetrics()
        a.windowManager.defaultDisplay.getRealMetrics(real)
        val c = a.resources.configuration
        return JSONObject()
            .put("realWidthPx", real.widthPixels)
            .put("realHeightPx", real.heightPixels)
            .put("density", real.density.toDouble())
            .put("densityDpi", real.densityDpi)
            .put("refreshRate", a.windowManager.defaultDisplay.refreshRate.toDouble())
            .put("screenWidthDp", c.screenWidthDp)
            .put("screenHeightDp", c.screenHeightDp)
            .put("smallestWidthDp", c.smallestScreenWidthDp)
            .put("orientation", if (c.orientation == 2) "landscape" else "portrait")
            .put("fontScale", c.fontScale.toDouble())
            .put("uiModeType", c.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK)
            .put("nightMode", c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
    }

    private fun memoryInfo(a: Activity): JSONObject {
        val am = a.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return JSONObject().put("totalMB", mi.totalMem / 1048576).put("availMB", mi.availMem / 1048576)
            .put("memoryClassMB", am.memoryClass)
    }

    private fun resolveJson(ri: ResolveInfo, pm: PackageManager): JSONObject {
        val ai = ri.activityInfo ?: ri.serviceInfo
        return JSONObject()
            .put("package", ai?.packageName)
            .put("class", ai?.name)
            .put("label", ri.loadLabel(pm)?.toString())
            .put("priority", ri.priority)
            .put("isDefault", ri.isDefault)
    }

    private fun intentHandlers(pm: PackageManager): JSONObject {
        val out = JSONObject()
        for (action in ACTIONS_TO_RESOLVE) {
            val intent = Intent(action)
            val all = if (action == Intent.ACTION_MEDIA_BUTTON) {
                pm.queryBroadcastReceivers(intent, 0)
            } else {
                pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            }
            val def = if (action == Intent.ACTION_MEDIA_BUTTON) null
            else pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            out.put(action, JSONObject()
                .put("defaultResolvesTo", def?.let {
                    "${it.activityInfo?.packageName}/${it.activityInfo?.name}"
                } ?: JSONObject.NULL)
                .put("handlers", JSONArray(all.map { resolveJson(it, pm) })))
        }
        // Màn hình chính (launcher) mặc định
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        out.put("HOME", JSONObject()
            .put("defaultResolvesTo", pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                ?.let { "${it.activityInfo?.packageName}/${it.activityInfo?.name}" } ?: JSONObject.NULL)
            .put("handlers", JSONArray(pm.queryIntentActivities(home, PackageManager.MATCH_ALL).map { resolveJson(it, pm) })))
        return out
    }

    private fun voiceSettings(c: Context): JSONObject {
        val out = JSONObject()
        for (key in listOf("assistant", "voice_interaction_service", "voice_recognition_service",
            "default_input_method", "enabled_accessibility_services")) {
            out.put(key, try { Settings.Secure.getString(c.contentResolver, key) ?: JSONObject.NULL }
            catch (t: Throwable) { "ERROR: ${t.javaClass.simpleName}" })
        }
        return out
    }

    private fun speechInfo(c: Context, pm: PackageManager): JSONObject = JSONObject()
        .put("recognitionAvailable", SpeechRecognizer.isRecognitionAvailable(c))
        .put("onDeviceRecognitionAvailable",
            if (Build.VERSION.SDK_INT >= 31) SpeechRecognizer.isOnDeviceRecognitionAvailable(c) else JSONObject.NULL)
        .put("recognitionServices", JSONArray(
            pm.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0).map { resolveJson(it, pm) }))
        .put("ttsEngines", JSONArray(
            pm.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0).map { resolveJson(it, pm) }))
        .put("recordAudioGranted",
            c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        .put("hasMicrophoneFeature", pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE))

    private fun audioInfo(c: Context): JSONObject {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val out = JSONObject().put("mode", am.mode).put("musicActive", am.isMusicActive)
        if (Build.VERSION.SDK_INT >= 23) {
            out.put("inputDevices", JSONArray(am.getDevices(AudioManager.GET_DEVICES_INPUTS)
                .map { "${it.type}:${it.productName}" }))
            out.put("outputDevices", JSONArray(am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .map { "${it.type}:${it.productName}" }))
        }
        return out
    }

    private fun youtubeInfo(pm: PackageManager): JSONObject {
        val out = JSONObject()
        val search = Intent(Intent.ACTION_SEARCH).setPackage("com.google.android.youtube").putExtra("query", "test")
        out.put("searchIntentHandlers", JSONArray(pm.queryIntentActivities(search, 0).map { resolveJson(it, pm) }))
        val url = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/results?search_query=test"))
        out.put("youtubeUrlHandlers", JSONArray(pm.queryIntentActivities(url, PackageManager.MATCH_ALL).map { resolveJson(it, pm) }))
        out.put("youtubeUrlDefault", pm.resolveActivity(url, PackageManager.MATCH_DEFAULT_ONLY)
            ?.let { "${it.activityInfo?.packageName}/${it.activityInfo?.name}" } ?: JSONObject.NULL)
        return out
    }

    @Suppress("DEPRECATION")
    private fun installedPackages(pm: PackageManager): JSONArray {
        val launchable = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL
        ).map { it.activityInfo.packageName }.toSet()
        return JSONArray(pm.getInstalledPackages(0).sortedBy { it.packageName }.map { p ->
            val ai = p.applicationInfo
            JSONObject()
                .put("package", p.packageName)
                .put("label", ai?.loadLabel(pm)?.toString())
                .put("versionName", p.versionName)
                .put("system", ai != null && (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
                .put("enabled", ai?.enabled ?: JSONObject.NULL)
                .put("launcher", p.packageName in launchable)
        })
    }
}
