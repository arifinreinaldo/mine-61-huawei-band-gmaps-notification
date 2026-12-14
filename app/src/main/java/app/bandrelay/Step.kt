package app.bandrelay

data class MapsFields(val title: String?, val primary: String?, val text: String?, val viewTexts: List<String>)

data class Step(val key: String, val title: String, val body: String, val getOff: Boolean)

// Distances, durations, clock times and stop counts. Case-sensitive, so bus "961M" keeps its "M".
// Maps can put U+00A0 or U+202F before a unit, and JVM \s does not match them.
private val NOISE = Regex(
    """\d+(?:[.,]\d+)?[\s\x{A0}\x{202F}]*(?:km|m|mi|ft)\b""" +
        """|\d+[\s\x{A0}\x{202F}]*(?:hrs?|hours?|h|mins?|minutes?|secs?|s)\b""" +
        """|\d{1,2}:\d{2}(?:[\s\x{A0}\x{202F}]*[AaPp]\.?[Mm]\.?)?""" +
        """|\d+[\s\x{A0}\x{202F}]*stops?\b"""
)
private val SEPARATORS = Regex("""[^\p{L}\p{N}]+""")
private val GET_OFF = listOf("Get off soon at", "Get off at", "Next stop")

private fun keyOf(s: String?) = s.orEmpty().replace(NOISE, " ").replace(SEPARATORS, " ").trim()

fun stepOf(fields: MapsFields): Step? {
    val title = fields.title?.trim()
    if (title.isNullOrEmpty()) return null
    val body = listOf(fields.primary, fields.text).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
    val off = (listOf(fields.title, fields.primary, fields.text) + fields.viewTexts)
        .mapNotNull { it?.trim() }
        .firstOrNull { line -> GET_OFF.any { line.startsWith(it) } }
    if (off != null) return Step("OFF:" + keyOf(off) + "|" + keyOf(title), off, body, true)
    return Step(keyOf(title).ifEmpty { keyOf(fields.text) }, title, body, false)
}

// A key stays quiet while it is current or was seen recently, so a flickering line cannot re-buzz.
// An older key buzzes again: a later leg can repeat it, and Maps previews must not use it up.
class StepGate(private val quietMs: Long = 120_000, private val now: () -> Long = System::currentTimeMillis) {
    private val seen = mutableMapOf<String, Long>()
    private var last: String? = null

    fun accept(step: Step): Boolean {
        val time = now()
        val previous = seen.put(step.key, time)
        if (step.key == last || (previous != null && time - previous <= quietMs)) return false
        last = step.key
        return true
    }

    fun reset() {
        seen.clear()
        last = null
    }
}
