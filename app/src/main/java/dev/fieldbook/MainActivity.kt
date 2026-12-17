package dev.fieldbook

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {
    private val ink = 0xff18352e.toInt()
    private val muted = 0xff52665f.toInt()
    private val green = 0xff176b58.toInt()
    private val paper = 0xfff5f4ef.toInt()
    private val white = Color.WHITE
    private val line = 0xffdce2da.toInt()
    private lateinit var store: VisitStore
    private val handler = Handler(Looper.getMainLooper())
    private var form = false
    private var selected = "Interested"
    private val outcomes = listOf("Interested", "Follow-up", "Not interested")
    private lateinit var root: LinearLayout
    private lateinit var shopInput: EditText
    private lateinit var noteInput: EditText
    private var lastDay: LocalDate? = null
    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val changed = SyncRunner(store).runOnce(now)
            if (!form && (changed || lastDay != LocalDate.now())) showToday()
            handler.postDelayed(this, 1000)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = VisitStore(this)
        if (savedInstanceState?.getBoolean("form") == true) {
            selected = savedInstanceState.getString("outcome") ?: outcomes.first()
            showForm(savedInstanceState.getString("shop") ?: "", savedInstanceState.getString("note") ?: "")
        } else showToday()
    }
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("form", form)
        if (form) {
            out.putString("shop", shopInput.text.toString())
            out.putString("note", noteInput.text.toString())
            out.putString("outcome", selected)
        }
    }
    override fun onResume() { super.onResume(); handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick); super.onPause() }
    override fun onDestroy() { store.close(); super.onDestroy() }
    @Deprecated("Legacy back callback")
    override fun onBackPressed() { if (form) showToday() else super.onBackPressed() }

    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun bg(color: Int, radius: Int, border: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun pad(v: View, l: Int, t: Int, r: Int, b: Int) = v.setPadding(dp(l), dp(t), dp(r), dp(b))
    private fun gap(parent: LinearLayout, size: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(size)))
    }
    private fun label(s: String, size: Int, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size.toFloat(); setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private fun reset() {
        root = column().apply { setBackgroundColor(paper) }
        setContentView(root)
    }
    private fun header(title: String, back: Boolean = false) {
        val bar = row()
        pad(bar, 20, 12, 20, 12)
        if (back) {
            val button = label("‹", 32, green).apply {
                gravity = Gravity.CENTER; contentDescription = "Back to visits"
                setOnClickListener { showToday() }
            }
            bar.addView(button, dp(42), dp(42))
        } else {
            val mark = label("F", 21, white, true).apply { gravity = Gravity.CENTER; background = bg(green, 12) }
            bar.addView(mark, dp(42), dp(42))
        }
        val name = label(title, 22, ink, true)
        pad(name, 12, 0, 0, 0)
        bar.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        if (!back) bar.addView(label("FIELD LOG", 11, green, true))
        root.addView(bar)
    }
    private fun scrollBody(): LinearLayout {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = column().apply { pad(this, 20, 12, 20, 24) }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return body
    }
    private fun primary(s: String, action: () -> Unit) = Button(this).apply {
        text = s; textSize = 16f; isAllCaps = false; setTextColor(white)
        backgroundTintList = null; background = bg(green, 16)
        setOnClickListener { action() }
    }
    private fun showToday() {
        form = false
        lastDay = LocalDate.now()
        reset(); header("Fieldbook")
        val body = scrollBody()
        val day = lastDay!!
        val zone = ZoneId.systemDefault()
        val visits = store.between(day.atStartOfDay(zone).toInstant().toEpochMilli(),
            day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        val hero = column().apply { background = bg(ink, 24); pad(this, 22, 20, 22, 20) }
        hero.addView(label(day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())).uppercase(Locale.getDefault()), 12, 0xffa9d9c7.toInt(), true))
        gap(hero, 8)
        hero.addView(label("Today's visits", 30, white, true))
        gap(hero, 12)
        val stats = row()
        stats.addView(label("${visits.size} logged", 15, white, true))
        stats.addView(label("  ·  ${visits.count { it.synced }} synced", 15, 0xffa9d9c7.toInt()))
        hero.addView(stats); body.addView(hero)
        gap(body, 24)
        body.addView(label("Visit activity", 21, ink, true))
        gap(body, 4)
        body.addView(label("Saved on this device", 13, muted))
        gap(body, 14)
        if (visits.isEmpty()) {
            val empty = column().apply { background = bg(white, 20, line); pad(this, 20, 24, 20, 24) }
            empty.addView(label("No visits yet", 19, ink, true))
            gap(empty, 6)
            empty.addView(label("Log your first shop visit to start today's record.", 15, muted))
            body.addView(empty)
        }
        for (visit in visits) {
            val card = column().apply { background = bg(white, 18, line); pad(this, 17, 16, 17, 16) }
            val top = row()
            top.addView(label(visit.shop, 19, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(label(if (visit.synced) "Synced" else "Pending", 12,
                if (visit.synced) green else 0xff86520b.toInt(), true).apply {
                background = bg(if (visit.synced) 0xffe1f3e9.toInt() else 0xffffefd4.toInt(), 20)
                pad(this, 10, 5, 10, 5)
            })
            card.addView(top); gap(card, 6)
            val time = Instant.ofEpochMilli(visit.createdAt).atZone(zone)
                .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
            card.addView(label("${visit.outcome}  ·  $time", 14, green, true))
            if (visit.note.isNotBlank()) {
                gap(card, 8); card.addView(label(visit.note, 15, muted))
            }
            body.addView(card); gap(body, 10)
        }
        val footer = column().apply { pad(this, 20, 8, 20, 16) }
        footer.addView(primary("+  Log a visit") { selected = outcomes.first(); showForm() }, -1, dp(56))
        root.addView(footer)
    }
    private fun field(hint: String, multiline: Boolean) = EditText(this).apply {
        this.hint = hint; textSize = 16f; setTextColor(ink); setHintTextColor(muted)
        background = bg(white, 14, line); pad(this, 14, 12, 14, 12)
        if (multiline) { gravity = Gravity.TOP; minLines = 4 }
        else { setSingleLine(true); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS }
    }
    private fun showForm(shop: String = "", note: String = "") {
        form = true
        reset(); header("Log a visit", true)
        val body = scrollBody()
        body.isFocusableInTouchMode = true
        body.addView(label("New visit", 30, ink, true))
        gap(body, 4); body.addView(label("This visit will be saved on your device first.", 15, muted))
        gap(body, 24)
        body.addView(label("Shop name", 15, ink, true)); gap(body, 8)
        shopInput = field("e.g. Corner Mart", false).apply { setText(shop) }
        body.addView(shopInput, -1, dp(54))
        gap(body, 22); body.addView(label("Outcome", 15, ink, true)); gap(body, 8)
        val choices = column()
        fun renderChoices() {
            choices.removeAllViews()
            for (outcome in outcomes) {
                val choice = label((if (selected == outcome) "●   " else "○   ") + outcome, 16,
                    if (selected == outcome) green else ink, selected == outcome).apply {
                    background = bg(if (selected == outcome) 0xffe1f3e9.toInt() else white, 14,
                        if (selected == outcome) green else line)
                    pad(this, 15, 12, 15, 12)
                    isClickable = true; isFocusable = true
                    setOnClickListener { selected = outcome; renderChoices() }
                }
                choices.addView(choice, -1, dp(48)); gap(choices, 8)
            }
        }
        renderChoices(); body.addView(choices)
        gap(body, 12); body.addView(label("Note (optional)", 15, ink, true)); gap(body, 8)
        noteInput = field("What happened at the shop?", true).apply { setText(note) }
        body.addView(noteInput, -1, -2)
        val footer = column().apply { pad(this, 20, 8, 20, 16) }
        footer.addView(primary("Save visit") {
            val name = shopInput.text.toString().trim()
            if (name.isEmpty()) { shopInput.error = "Enter a shop name"; shopInput.requestFocus() }
            else {
                store.save(name, selected, noteInput.text.toString().trim(), System.currentTimeMillis())
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(shopInput.windowToken, 0)
                showToday()
            }
        }, -1, dp(56))
        root.addView(footer)
    }
}
