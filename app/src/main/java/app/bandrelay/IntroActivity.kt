package app.bandrelay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

fun agreed(context: Context) =
    context.getSharedPreferences("relay", Context.MODE_PRIVATE).getBoolean("agreed", false)

private val PAGES = listOf(
    "Your stop, on your wrist" to
        "Google Maps shows your route on the phone. This app sends each new step to your Huawei Band, so the phone can stay in your pocket.",
    "How it works" to
        "Maps posts a navigation notification. This app reads it and posts a short one. Huawei Health sends that to the band. When it is time to get off, the app sends the alert three times.",
    "What you need" to
        "Google Maps in English, the Huawei Health app, and a paired band. Only the Huawei Band 7 is tested. In Huawei Health, turn on notifications for this app.",
    "Good to know" to
        "This is not a Huawei or Google app. A notification can be late or missed, so keep an eye on your stop.",
    "What this app reads" to
        "To do its job, the app needs notification access. It uses that access to read Google Maps navigation notifications, which can include stop names and your destination. It ignores all other notifications. It sends the step text to your band through Huawei Health. It does not send your data to the developer or anyone else.",
)

class IntroActivity : Activity() {
    private var page = 0
    private var downX = 0f
    private var downY = 0f
    private lateinit var scroll: ScrollView
    private lateinit var title: TextView
    private lateinit var body: TextView
    private lateinit var dots: TextView
    private lateinit var back: Button
    private lateinit var next: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = savedInstanceState?.getInt("page") ?: 0
        title = text(android.R.style.TextAppearance_DeviceDefault_Large).apply {
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        body = text(android.R.style.TextAppearance_DeviceDefault_Medium)
        dots = text(android.R.style.TextAppearance_DeviceDefault_Medium)
        back = Button(this).apply {
            text = "Back"
            setOnClickListener { show(page - 1) }
        }
        next = Button(this).apply { setOnClickListener { if (page < PAGES.lastIndex) show(page + 1) else finishIntro() } }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(32), dp(32), dp(32), dp(24))
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_launcher) }, dp(128), dp(128))
            addView(title, params(32))
            addView(body, params(16))
        }
        scroll = ScrollView(this).apply { addView(column) }
        val buttons = LinearLayout(this).apply {
            addView(back, LinearLayout.LayoutParams(0, -2, 1f))
            addView(next, LinearLayout.LayoutParams(0, -2, 1f))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(dots, params(8))
            addView(buttons, params(8))
        })
        show(page)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", page)
    }

    // Swipe left or right to turn the page. The buttons do the same for people who cannot swipe.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
        } else if (event.action == MotionEvent.ACTION_UP) {
            val dx = event.x - downX
            if (abs(dx) > dp(64) && abs(dx) > 2 * abs(event.y - downY)) show(page + if (dx < 0) 1 else -1)
        }
        return super.dispatchTouchEvent(event)
    }

    private fun show(target: Int) {
        page = target.coerceIn(0, PAGES.lastIndex)
        val (heading, explanation) = PAGES[page]
        title.text = heading
        body.text = explanation
        dots.text = PAGES.indices.joinToString(" ") { if (it == page) "\u25CF" else "\u25CB" }
        dots.contentDescription = "Page ${page + 1} of ${PAGES.size}"
        back.visibility = if (page == 0) View.INVISIBLE else View.VISIBLE
        next.text = when {
            page < PAGES.lastIndex -> "Next"
            agreed(this) -> "Done"
            else -> "I agree"
        }
        scroll.scrollTo(0, 0)
    }

    private fun finishIntro() {
        if (!agreed(this)) {
            getSharedPreferences("relay", MODE_PRIVATE).edit().putBoolean("agreed", true).apply()
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }

    private fun text(appearance: Int) = TextView(this).apply {
        setTextAppearance(appearance)
        gravity = Gravity.CENTER_HORIZONTAL
    }

    private fun params(topDp: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(topDp) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
