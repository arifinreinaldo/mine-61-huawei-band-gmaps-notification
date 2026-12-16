package app.bandrelay

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime

class MapsListener : NotificationListenerService() {
    private val gate = StepGate()
    private val handler = Handler(Looper.getMainLooper())
    private var lastLog: String? = null
    private var transit = false
    private val alerted = mutableSetOf<String>()
    private var repeat: Runnable? = null

    // Maps can remove and re-post its notification under a new ID mid-trip, in either order.
    // shortcut: a new trip started within 5 s of the last one keeps the old gate; tune from the "removed" log lines.
    private val endTrip = Runnable {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val ended = active.none(::isMapsNav)
        append(JSONObject().put("endTrip", ended))
        if (ended) {
            gate.reset()
            stopRepeat()
            Relay.cancel(this)
            transit = false
            handler.removeCallbacks(poll)
        }
    }

    // The network read runs on its own thread; all state and Relay.post stay on the main thread.
    private val poll = object : Runnable {
        override fun run() {
            Thread {
                val lines = fetchTrainAlerts(BuildConfig.LTA_KEY)?.let(::disruptedLines)
                handler.post { onLines(lines) }
            }.start()
            handler.postDelayed(this, 5 * 60_000L)
        }
    }

    @Suppress("DEPRECATION")
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Read nothing before the user agrees to the disclosure in the intro.
        if (!isMapsNav(sbn) || !agreed(this)) return
        handler.removeCallbacks(endTrip)
        // A throw here would kill the process mid-trip, so log it instead.
        runCatching { handle(sbn) }.onFailure { append(JSONObject().put("error", it.toString())) }
    }

    @Suppress("DEPRECATION")
    private fun handle(sbn: StatusBarNotification) {
        val n = sbn.notification
        // Transit turns on from any post with the custom view and turns off only at the trip end.
        if (n.bigContentView != null && !transit) {
            transit = true
            alerted.clear()
            if (BuildConfig.LTA_KEY.isNotEmpty()) handler.post(poll)
        }
        val views = viewTexts(n)
        val fields = MapsFields(
            n.extras.text(Notification.EXTRA_TITLE),
            n.extras.text("android.ongoingActivityNoti.primaryInfo"),
            n.extras.text(Notification.EXTRA_TEXT),
            views.getOrDefault(emptyList()),
        )
        log(sbn, fields.viewTexts, views.exceptionOrNull())
        val step = stepOf(fields) ?: return
        if (!enabled() || !gate.accept(step)) return
        stopRepeat() // A newer step must not be overwritten by an older one.
        if (Relay.post(this, step.title, step.body) && step.getOff) buzzAgain(step, 2)
    }

    // The band has one fixed buzz per notification, so a get-off step is posted three times.
    private fun buzzAgain(step: Step, times: Int) {
        repeat = Runnable {
            if (enabled() && Relay.post(this, step.title, step.body) && times > 1) buzzAgain(step, times - 1)
        }.also { handler.postDelayed(it, 3_000) }
    }

    private fun stopRepeat() {
        repeat?.let(handler::removeCallbacks)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!isMapsNav(sbn)) return
        append(JSONObject().put("removed", sbn.key))
        handler.removeCallbacks(endTrip)
        handler.postDelayed(endTrip, 5_000)
    }

    override fun onListenerDisconnected() {
        handler.removeCallbacksAndMessages(null)
        // No-op unless the system snoozed this listener; a crash or reinstall still needs an access toggle.
        NotificationListenerService.requestRebind(ComponentName(this, MapsListener::class.java))
        transit = false
        gate.reset()
        Relay.cancel(this)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        transit = false
        super.onDestroy()
    }

    private fun onLines(lines: Set<String>?) {
        // null means the read failed: keep the alerted lines, so the same disruption does not buzz again.
        if (!transit || lines == null) return
        alerted.retainAll(lines)
        // One post for all new lines: each post cancels the one before it.
        val new = lines - alerted
        if (new.isEmpty() || !enabled()) return
        if (Relay.post(this, "${new.joinToString()} disrupted", "Check Maps before you board")) alerted += new
    }

    private fun enabled() = getSharedPreferences("relay", MODE_PRIVATE).getBoolean("enabled", true)

    private fun isMapsNav(sbn: StatusBarNotification) =
        sbn.packageName == "com.google.android.apps.maps" && sbn.notification.category == "navigation"

    // Bundle.getString returns null for a SpannableString, and Maps sends some titles as SpannableString.
    private fun Bundle.text(key: String) = getCharSequence(key)?.toString()

    // The custom view belongs to Maps and can fail to inflate in this app.
    @Suppress("DEPRECATION")
    private fun viewTexts(n: Notification): Result<List<String>> = runCatching {
        val out = mutableListOf<String>()
        fun collect(v: View) {
            if (v.visibility != View.VISIBLE) return // isShown() is always false for a detached view.
            if (v is TextView) v.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out += it }
            if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i))
        }
        n.bigContentView?.apply(this, FrameLayout(this))?.let { collect(it) }
        out
    }

    private fun log(sbn: StatusBarNotification, viewTexts: List<String>, viewError: Throwable?) {
        val bundle = sbn.notification.extras
        val extras = JSONObject()
        for (k in bundle.keySet()) {
            @Suppress("DEPRECATION")
            val v = runCatching { bundle.get(k) }.getOrNull()
            if (v is CharSequence) extras.put(k, v.toString())
        }
        val entry = JSONObject().put("key", sbn.key).put("extras", extras).put("viewTexts", JSONArray(viewTexts))
        runCatching { saveIcon(sbn.notification)?.let { entry.put("icon", it) } }
        if (viewError != null) entry.put("viewError", viewError.toString())
        val line = entry.toString()
        if (line == lastLog) return
        lastLog = line
        append(entry)
    }

    // The turn direction exists only in this picture. Each distinct one is saved once, named by its pixels.
    private fun saveIcon(n: Notification): String? {
        if (!BuildConfig.DEBUG) return null
        val drawable = n.getLargeIcon()?.loadDrawable(this) ?: return null
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, 96, 96)
        drawable.draw(Canvas(bitmap))
        val pixels = IntArray(96 * 96)
        bitmap.getPixels(pixels, 0, 96, 0, 0, 96, 96)
        val name = "icon_${Integer.toHexString(pixels.contentHashCode())}.png"
        val file = File(getExternalFilesDir(null) ?: filesDir, name)
        if (!file.exists()) file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name
    }

    // The trip log holds stop names, so only the debug build writes it.
    private fun append(entry: JSONObject) {
        if (!BuildConfig.DEBUG) return
        runCatching {
            entry.put("time", LocalDateTime.now().toString())
            File(getExternalFilesDir(null) ?: filesDir, "trip.jsonl").appendText("$entry\n")
        }
    }
}
