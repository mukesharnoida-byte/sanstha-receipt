package org.vaishnav.samiti

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var db: Db
    private lateinit var lv: ListView
    private lateinit var sum: TextView
    private var items: List<Txn> = emptyList()

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        db = Db(this)
        askPermissions()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        // Header: logo + sanstha ka naam
        val head = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(0xFFFFF3E0.toInt())
        }
        val logo = ImageView(this)
        U.asset(this, "logo.png")?.let { logo.setImageBitmap(it) }
        head.addView(logo, LinearLayout.LayoutParams(dp(56), dp(56)))
        head.addView(TextView(this).apply {
            text = "श्री वैष्णव ब्राह्मण (च.स.) जन जागरण समिति (रजि)\nसदस्यता रसीद एवं हिसाब"
            setTextColor(0xFFC62828.toInt())
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), 0, 0, 0)
        })
        root.addView(head)

        sum = TextView(this).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            textSize = 14f
            setTextColor(0xFF1A237E.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(sum)

        fun btn(t: String, f: () -> Unit) = Button(this).apply {
            text = t
            textSize = 11f
            setOnClickListener { f() }
        }

        fun row(vararg bs: Button) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (x in bs) r.addView(x, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(r)
        }

        row(
            btn("पुराने SMS लाएँ") { importInbox() },
            btn("+ खर्च जोड़ें") { addExpense() },
            btn("QR भेजें") { sendQr() }
        )
        row(
            btn("Excel स्टेटमेंट") { statement(true) },
            btn("PDF स्टेटमेंट") { statement(false) }
        )

        lv = ListView(this)
        root.addView(lv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        lv.setOnItemClickListener { _, _, pos, _ -> onTap(items[pos]) }
        lv.setOnItemLongClickListener { _, _, pos, _ ->
            val t = items[pos]
            if (t.sms.isEmpty()) {
                AlertDialog.Builder(this).setMessage("यह खर्च हटाएँ?")
                    .setPositiveButton("हटाएँ") { _, _ -> db.delete(t.id); refresh() }
                    .setNegativeButton("नहीं", null).show()
            }
            true
        }
        refresh()
    }

    private var pendingCopy: File? = null
    private var pendingNo = ""

    private fun sendToTreasurer(f: File, no: String) {
        U.sendWhatsApp(this, f, "image/jpeg", Cfg.TREASURER, waText(no))
    }

    override fun onResume() {
        super.onResume()
        refresh()
        val pf = pendingCopy
        if (pf != null) {
            val no = pendingNo
            pendingCopy = null
            AlertDialog.Builder(this)
                .setTitle("रसीद $no भेज दी?")
                .setMessage("अब यही रसीद कोषाध्यक्ष (${Cfg.TREASURER}) को भी भेजें।")
                .setPositiveButton("कोषाध्यक्ष को भेजें") { _, _ -> sendToTreasurer(pf, no) }
                .setNegativeButton("बाद में", null)
                .show()
            return
        }
        val id = intent?.getLongExtra("txn", 0L) ?: 0L
        if (id > 0) {
            intent.removeExtra("txn")
            db.get(id)?.let { openReceipt(it) }
        }
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i)
    }

    private fun askPermissions() {
        val need = ArrayList<String>()
        need.add(Manifest.permission.RECEIVE_SMS)
        need.add(Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = need.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(rc, p, r)
        if (checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) importInbox()
    }

    // ------------------------------------------------------------- list

    private fun refresh() {
        items = db.all()
        val ots = Cfg.openingTs(db)
        var cr = 0.0
        var dr = 0.0
        for (t in items) {
            if (t.ts <= ots) continue
            if (t.type == "credit") cr += t.amount else dr += t.amount
        }
        val bankBal = items.firstOrNull { it.bal > 0 }?.bal
        sum.text = "प्रारंभिक ₹${U.money(Cfg.OPENING_BAL)} + जमा ₹${U.money(cr)} - खर्च ₹${U.money(dr)}\n" +
            "शेष ₹${U.money(Cfg.OPENING_BAL + cr - dr)}" +
            (if (bankBal != null) "   (बैंक SMS शेष ₹${U.money(bankBal)})" else "")
        val lines = items.map { t ->
            val sign = if (t.type == "credit") "जमा" else "खर्च"
            val l1 = "${U.date(t.ts)}   ₹${U.money(t.amount)} $sign" +
                when {
                    t.ts <= ots -> "   (प्रारंभिक शेष में शामिल)"
                    t.receiptNo.isNotEmpty() && t.name.isEmpty() -> "   रसीद ${t.receiptNo} (विवरण बाकी)"
                    t.receiptNo.isNotEmpty() -> "   ✔ ${t.receiptNo}"
                    t.type == "credit" -> "   (रसीद बाकी)"
                    else -> ""
                }
            val l2 = when {
                t.name.isNotEmpty() -> t.name
                t.note.isNotEmpty() -> t.note
                t.ref.isNotEmpty() -> "Ref: ${t.ref}"
                else -> ""
            }
            if (l2.isEmpty()) l1 else "$l1\n$l2"
        }
        lv.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, lines)
    }

    private fun onTap(t: Txn) {
        if (t.type != "credit") return
        if (t.receiptNo.isEmpty() || t.name.isEmpty()) {
            openReceipt(t)
            return
        }
        AlertDialog.Builder(this).setTitle("रसीद ${t.receiptNo}")
            .setItems(arrayOf("सदस्य को WhatsApp पर फिर भेजें", "कोषाध्यक्ष (${Cfg.TREASURER}) को भेजें", "रसीद बदलें")) { _, w ->
                val f = File(t.jpg)
                when (w) {
                    0 -> if (f.exists()) U.sendWhatsApp(this, f, "image/jpeg", t.mobile, waText(t.receiptNo))
                    else U.toast(this, "रसीद फाइल नहीं मिली, 'रसीद बदलें' से दोबारा बनाएँ")
                    1 -> if (f.exists()) sendToTreasurer(f, t.receiptNo)
                    else U.toast(this, "रसीद फाइल नहीं मिली, 'रसीद बदलें' से दोबारा बनाएँ")
                    else -> openReceipt(t)
                }
            }.show()
    }

    private fun waText(no: String) =
        "श्री वैष्णव ब्राह्मण (च.स.) जन जागरण समिति (रजि) - सदस्यता शुल्क रसीद $no। धन्यवाद।"

    // ------------------------------------------------------ receipt form

    private fun openReceipt(t: Txn) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }
        fun et(h: String, v: String, type: Int) = EditText(this).apply {
            hint = h; setText(v); inputType = type
        }
        val name = et("नाम", t.name, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val mob = et("मोबाइल नं. (10 अंक)", t.mobile, InputType.TYPE_CLASS_PHONE)
        val addr = et("पता", t.address, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        val opts = Posts.options(t.amount)
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, opts)
        if (t.post.isNotEmpty()) {
            val i = opts.indexOf(t.post)
            if (i >= 0) sp.setSelection(i)
        }
        box.addView(TextView(this).apply {
            text = "₹${U.money(t.amount)}  |  ${U.date(t.ts)}\nRef: ${t.ref.ifEmpty { "-" }}"
            setTextColor(0xFF2E7D32.toInt()); typeface = Typeface.DEFAULT_BOLD
        })
        box.addView(name); box.addView(mob); box.addView(addr)
        box.addView(TextView(this).apply { text = "पद / श्रेणी"; setPadding(0, dp(8), 0, 0) })
        box.addView(sp)

        val dlg = AlertDialog.Builder(this)
            .setTitle(if (t.receiptNo.isEmpty()) "नई रसीद" else "रसीद ${t.receiptNo}")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("फाइनल + WhatsApp", null)
            .setNegativeButton("रद्द", null)
            .create()
        dlg.show()
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val n = name.text.toString().trim()
            val m = mob.text.toString().filter { it.isDigit() }.takeLast(10)
            val a = addr.text.toString().trim()
            val post = sp.selectedItem.toString()
            if (n.isEmpty()) { U.toast(this, "नाम लिखें"); return@setOnClickListener }
            if (m.length != 10) { U.toast(this, "10 अंक का मोबाइल नं. लिखें"); return@setOnClickListener }
            dlg.dismiss()
            finalizeReceipt(t, n, m, a, post)
        }
    }

    private fun finalizeReceipt(t: Txn, name: String, mobile: String, addr: String, post: String) {
        val no = if (t.receiptNo.isNotEmpty()) t.receiptNo else Cfg.nextReceiptNo(db)

        val bmp: Bitmap = Receipt.render(this, no, U.date(t.ts), name, mobile, addr, t.amount, t.ref, post)
        val f = Auto.saveJpg(this, bmp, no)

        db.finalizeReceipt(t.id, no, name, mobile, addr, post, f.path)
        refresh()
        // Pehle sadasya ko, wapas aane par kosadhyaksh ko bhejne ka sawal
        pendingCopy = f
        pendingNo = no
        U.sendWhatsApp(this, f, "image/jpeg", mobile, waText(no))
    }

    // ------------------------------------------------------------ others

    private fun addExpense() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }
        val amt = EditText(this).apply {
            hint = "राशि (₹)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val note = EditText(this).apply { hint = "खर्च का विवरण"; inputType = InputType.TYPE_CLASS_TEXT }
        box.addView(amt); box.addView(note)
        AlertDialog.Builder(this).setTitle("खर्च जोड़ें").setView(box)
            .setPositiveButton("सेव") { _, _ ->
                val a = amt.text.toString().toDoubleOrNull()
                if (a == null || a <= 0) U.toast(this, "सही राशि लिखें")
                else {
                    db.insert(System.currentTimeMillis(), "debit", a, "", "", note.text.toString().trim())
                    refresh()
                }
            }.setNegativeButton("रद्द", null).show()
    }

    private fun importInbox() {
        if (checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return
        var added = 0
        val ots = Cfg.openingTs(db)
        try {
            contentResolver.query(
                Uri.parse("content://sms/inbox"), arrayOf("date", "body"),
                "body LIKE ?", arrayOf("%9476%"), "date ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val body = c.getString(1) ?: continue
                    val p = Parser.parse(body) ?: continue
                    val ts = p.ts ?: c.getLong(0)
                    // Opening entry (ya usse purani) ko chhodkar sirf naye SMS lena
                    if (ts < ots && p.ref != Cfg.OPENING_REF) continue
                    val id = db.addFromSms(ts, p, body)
                    if (id > 0) {
                        added++
                        if (p.type == "credit") try { Auto.makeDraft(this, db, id) } catch (e: Exception) { }
                    }
                }
            }
        } catch (e: Exception) {
            U.toast(this, "SMS पढ़ने में दिक्कत: ${e.message}")
        }
        refresh()
        if (added > 0) U.toast(this, "$added नई एंट्री मिलीं")
    }

    private fun sendQr() {
        val bmp = U.asset(this, "qr.png")
        if (bmp == null) {
            U.toast(this, "qr.png फाइल app में नहीं मिली (assets फोल्डर में डालें)")
            return
        }
        val f = File(cacheDir, "exports").apply { mkdirs() }.let { File(it, "Bank_QR.png") }
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        U.sendWhatsApp(this, f, "image/png", null, "श्री वैष्णव ब्राह्मण (च.स.) जन जागरण समिति (रजि) - सदस्यता शुल्क जमा करने हेतु QR कोड। भुगतान के बाद रसीद/स्क्रीनशॉट कोषाध्यक्ष को भेजें।")
    }

    private fun statement(excel: Boolean) {
        val labels = arrayOf("इस महीने", "पिछले 30 दिन", "इस वित्त वर्ष (अप्रैल से)", "सारा हिसाब")
        AlertDialog.Builder(this).setTitle("अवधि चुनें").setItems(labels) { _, w ->
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance()
            val from: Long = when (w) {
                0 -> { cal.set(Calendar.DAY_OF_MONTH, 1); startOfDay(cal) }
                1 -> now - 30L * 24 * 3600 * 1000
                2 -> {
                    if (cal.get(Calendar.MONTH) < Calendar.APRIL) cal.add(Calendar.YEAR, -1)
                    cal.set(Calendar.MONTH, Calendar.APRIL); cal.set(Calendar.DAY_OF_MONTH, 1)
                    startOfDay(cal)
                }
                else -> 0L
            }
            val label = if (w == 3) "सारा हिसाब" else "${U.date(from)} से ${U.date(now)}"
            try {
                if (excel) U.share(this, Exporter.xlsx(this, db, from, now, label),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                else U.share(this, Exporter.pdf(this, db, from, now, label), "application/pdf")
            } catch (e: Exception) {
                U.toast(this, "स्टेटमेंट बनाने में दिक्कत: ${e.message}")
            }
        }.show()
    }

    private fun startOfDay(c: Calendar): Long {
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
}
