package org.vaishnav.samiti

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream

object Auto {

    fun saveJpg(ctx: Context, bmp: Bitmap, no: String): File {
        val dir = File(ctx.filesDir, "receipts").apply { mkdirs() }
        val f = File(dir, "Receipt_" + no.replace("/", "_") + ".jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return f
    }

    /**
     * SMS aate hi: receipt number (00051 se) + pad + transaction number bhar kar
     * JPG apne aap bana deta hai. Naam, mobile, pata baad me bhare jaate hain.
     */
    fun makeDraft(ctx: Context, db: Db, id: Long): Txn? {
        val t = db.get(id) ?: return null
        if (t.type != "credit" || t.receiptNo.isNotEmpty()) return t
        if (t.ts <= Cfg.openingTs(db)) return t   // opening balance wali entry
        val no = Cfg.nextReceiptNo(db)
        val post = Posts.options(t.amount)[0]
        val bmp = Receipt.render(ctx, no, U.date(t.ts), "", "", "", t.amount, t.ref, post)
        val f = saveJpg(ctx, bmp, no)
        db.finalizeReceipt(id, no, "", "", "", post, f.path)
        return db.get(id)
    }
}
