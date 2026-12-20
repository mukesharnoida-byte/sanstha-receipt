package org.vaishnav.samiti

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Sanstha ki fixed settings. */
object Cfg {
    /** Is SMS ke baad ka shesh: 36356.67 (SMS: REF NO 672029477806, 20-12-2026 13:50:09) */
    const val OPENING_BAL = 36356.67
    const val OPENING_REF = "672029477806"
    const val OPENING_TS_FALLBACK = 1797754809000L

    /** Har receipt ki copy is number par bhi jati hai (kosadhyaksh) */
    const val TREASURER = "7599166555"

    /** Pehli receipt ka number */
    const val FIRST_RECEIPT = 51

    /** Opening wali entry ka time. Isse pehle/barabar ki entries balance me nahi jodi jaati. */
    fun openingTs(db: Db): Long =
        db.all().firstOrNull { it.ref == OPENING_REF }?.ts ?: OPENING_TS_FALLBACK

    fun nextReceiptNo(db: Db): String =
        String.format(Locale.US, "%05d", FIRST_RECEIPT + db.receiptCount())
}

/** Bank SMS (account 9476) se amount, credit/debit, reference, tarikh aur balance nikalta hai. */
object Parser {
    data class P(val type: String, val amount: Double, val ref: String, val ts: Long?, val bal: Double)

    private val amtRe = Regex("(?:Rs\\.?|INR|₹)\\s*:?\\s*([0-9,]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE)
    private val refRe = Regex(
        "(?:ref(?:erence)?\\s*(?:no\\.?|number|id)?|utr|rrn|txn\\s*id)\\s*[:\\-]?\\s*([A-Za-z0-9]{6,})",
        RegexOption.IGNORE_CASE
    )
    private val dtRe = Regex("(\\d{2}-\\d{2}-\\d{4})\\s*(\\d{2}:\\d{2}:\\d{2})")
    private val balRe = Regex(
        "AVL\\s*BAL(?:ANCE)?\\s*(?:Rs\\.?|INR|₹)?\\s*:?\\s*([0-9,]+(?:\\.[0-9]+)?)",
        RegexOption.IGNORE_CASE
    )

    fun parse(body: String): P? {
        if (!body.contains("9476")) return null
        val low = body.lowercase()
        val type = when {
            low.contains("debit") -> "debit"
            low.contains("credit") -> "credit"
            else -> return null
        }
        val amount = amtRe.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        val ref = refRe.find(body)?.groupValues?.get(1) ?: ""
        val bal = balRe.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: 0.0
        val ts = dtRe.find(body)?.let {
            try {
                val f = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.US)
                f.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                f.parse(it.groupValues[1] + " " + it.groupValues[2])?.time
            } catch (e: Exception) {
                null
            }
        }
        return P(type, amount, ref, ts, bal)
    }
}

/** Raashi ke hisaab se pad ki list. Sabse sahi pad sabse upar aata hai. */
object Posts {
    private val all = listOf(
        "केंद्रीय कार्यकारिणी सदस्य",
        "प्रदेश अध्यक्ष एवं उपाध्यक्ष",
        "अन्य प्रदेशों के पदाधिकारी / सदस्य",
        "जनपद अध्यक्ष एवं उपाध्यक्ष",
        "अन्य जनपद के पदाधिकारी / सदस्य",
        "पारिवारिक सदस्य",
        "सामान्य सदस्य",
        "अन्य / सहयोग राशि"
    )

    fun options(amount: Double): List<String> {
        val first = when (amount.toInt()) {
            5100 -> listOf(all[0], all[1])
            2100 -> listOf(all[2], all[3])
            1100 -> listOf(all[4])
            500 -> listOf(all[5])
            100 -> listOf(all[6])
            else -> listOf(all[7])
        }
        return first + all.filter { it !in first }
    }
}
