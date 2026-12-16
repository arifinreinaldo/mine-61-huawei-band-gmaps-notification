package app.bandrelay

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private var tests = 0
    private val prefs by lazy { getSharedPreferences("relay", MODE_PRIVATE) }
    private lateinit var headline: TextView
    private lateinit var fix: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!agreed(this)) {
            startActivity(Intent(this, IntroActivity::class.java))
            finish()
            return
        }
        headline = text(android.R.style.TextAppearance_DeviceDefault_Large).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        fix = Button(this)
        val result = text(android.R.style.TextAppearance_DeviceDefault_Medium).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(24))
        }
        column.add(headline)
        column.add(fix, 16)
        column.add(Switch(this).apply {
            text = "Send Maps steps to my band"
            setTextAppearance(android.R.style.TextAppearance_DeviceDefault_Medium)
            minHeight = dp(48)
            isChecked = prefs.getBoolean("enabled", true)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean("enabled", on).apply()
                refresh()
            }
        }, 24)
        column.add(Button(this).apply {
            text = "Send test to band"
            setOnClickListener {
                val sent = Relay.post(context, "Band Notify test ${tests + 1}", "Walk 4 min to your stop")
                result.text = if (sent) "Test ${++tests} sent. Check your band."
                else "Not sent. Allow notifications for Band Notify first."
                refresh()
            }
        }, 24)
        column.add(result, 8)
        column.add(text(android.R.style.TextAppearance_DeviceDefault_Small).apply {
            text = "Nothing on the band? In Huawei Health, open your band's notification settings and turn on Band Notify."
        }, 8)
        column.add(Button(this).apply {
            text = "How it works"
            setOnClickListener { startActivity(Intent(context, IntroActivity::class.java)) }
        }, 24)
        if (BuildConfig.DEBUG && BuildConfig.LTA_KEY.isEmpty()) {
            column.add(text(android.R.style.TextAppearance_DeviceDefault_Small).apply {
                text = "MRT disruption alerts are off. This build has no LTA key."
            }, 24)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(column)
        })
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    // Both permissions change outside the app, so read them again on every return.
    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) =
        refresh()

    private fun refresh() {
        val canPost = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        val listener = ComponentName(this, MapsListener::class.java)
        val canRead = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == listener }
        headline.text = when {
            !canPost -> "Allow notifications so your band can receive steps"
            !canRead -> "Turn on notification access to read Maps steps"
            !prefs.getBoolean("enabled", true) -> "Paused. Maps steps are not sent."
            else -> "Ready. Start public transport navigation in Google Maps."
        }
        fix.visibility = if (canPost && canRead) View.GONE else View.VISIBLE
        fix.text = if (!canPost) "Allow notifications" else "Turn on notification access"
        fix.setOnClickListener {
            startActivity(
                if (!canPost) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            )
        }
    }

    private fun text(appearance: Int) = TextView(this).apply { setTextAppearance(appearance) }

    private fun LinearLayout.add(view: View, topDp: Int = 0) =
        addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(topDp) })

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
