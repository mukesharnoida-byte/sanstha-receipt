package org.vaishnav.samiti

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Txn(
    val id: Long,
    val ts: Long,
    val type: String,      // "credit" ya "debit"
    val amount: Double,
    val ref: String,
    val sms: String,
    val note: String,
    val receiptNo: String,
    val name: String,
    val mobile: String,
    val address: String,
    val post: String,
    val jpg: String,
    val bal: Double        // SMS me bataya gaya bank balance
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "samiti.db", null, 2) {

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL(
            "CREATE TABLE txn(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, type TEXT, " +
                "amount REAL, ref TEXT, sms TEXT, note TEXT, receipt_no TEXT, name TEXT, " +
                "mobile TEXT, address TEXT, post TEXT, jpg TEXT, bal REAL DEFAULT 0)"
        )
    }

    override fun onUpgrade(d: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) d.execSQL("ALTER TABLE txn ADD COLUMN bal REAL DEFAULT 0")
    }

    private fun map(c: Cursor) = Txn(
        c.getLong(0), c.getLong(1), c.getString(2) ?: "", c.getDouble(3),
        c.getString(4) ?: "", c.getString(5) ?: "", c.getString(6) ?: "",
        c.getString(7) ?: "", c.getString(8) ?: "", c.getString(9) ?: "",
        c.getString(10) ?: "", c.getString(11) ?: "", c.getString(12) ?: "",
        c.getDouble(13)
    )

    private val cols = "id,ts,type,amount,ref,sms,note,receipt_no,name,mobile,address,post,jpg,bal"

    fun insert(ts: Long, type: String, amount: Double, ref: String, sms: String, note: String, bal: Double = 0.0): Long {
        val cv = ContentValues().apply {
            put("ts", ts); put("type", type); put("amount", amount); put("ref", ref)
            put("sms", sms); put("note", note); put("receipt_no", ""); put("name", "")
            put("mobile", ""); put("address", ""); put("post", ""); put("jpg", ""); put("bal", bal)
        }
        return writableDatabase.insert("txn", null, cv)
    }

    /** SMS se aayi entry. Duplicate ho to -1 lautata hai. */
    fun addFromSms(ts: Long, p: Parser.P, body: String): Long {
        val d = writableDatabase
        d.rawQuery("SELECT id FROM txn WHERE sms=? AND ts=?", arrayOf(body, ts.toString())).use {
            if (it.moveToFirst()) return -1
        }
        if (p.ref.isNotEmpty()) {
            d.rawQuery("SELECT id FROM txn WHERE ref=? AND type=?", arrayOf(p.ref, p.type)).use {
                if (it.moveToFirst()) return -1
            }
        }
        return insert(ts, p.type, p.amount, p.ref, body, "", p.bal)
    }

    fun all(): List<Txn> {
        val out = ArrayList<Txn>()
        readableDatabase.rawQuery("SELECT $cols FROM txn ORDER BY ts DESC", null).use {
            while (it.moveToNext()) out.add(map(it))
        }
        return out
    }

    fun get(id: Long): Txn? {
        readableDatabase.rawQuery("SELECT $cols FROM txn WHERE id=?", arrayOf(id.toString())).use {
            return if (it.moveToFirst()) map(it) else null
        }
    }

    fun finalizeReceipt(id: Long, no: String, name: String, mobile: String, addr: String, post: String, jpg: String) {
        val cv = ContentValues().apply {
            put("receipt_no", no); put("name", name); put("mobile", mobile)
            put("address", addr); put("post", post); put("jpg", jpg)
        }
        writableDatabase.update("txn", cv, "id=?", arrayOf(id.toString()))
    }

    /** Ab tak kitni receipt-numbers de di gayi hain. */
    fun receiptCount(): Int =
        DatabaseUtils.queryNumEntries(readableDatabase, "txn", "receipt_no<>''").toInt()

    fun delete(id: Long) {
        writableDatabase.delete("txn", "id=?", arrayOf(id.toString()))
    }
}
