package org.vaishnav.samiti

/** Bank SMS (account 9476) se amount, credit/debit aur reference number nikalta hai. */
object Parser {
    data class P(val type: String, val amount: Double, val ref: String)

    private val amtRe = Regex("(?:Rs\\.?|INR|₹)\\s*:?\\s*([0-9,]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE)
    private val refRe = Regex(
        "(?:ref(?:erence)?\\s*(?:no\\.?|number|id)?|utr|rrn|txn\\s*id)\\s*[:\\-]?\\s*([A-Za-z0-9]{6,})",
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
        return P(type, amount, ref)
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
