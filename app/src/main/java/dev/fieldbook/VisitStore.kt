package dev.fieldbook

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

data class Visit(
    val id: String, val shop: String, val outcome: String, val note: String,
    val createdAt: Long, val synced: Boolean, val attempts: Int, val nextAt: Long
)

class VisitStore(context: Context) : SQLiteOpenHelper(context, "fieldbook.db", null, 1), SyncQueue {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE visits (
            id TEXT PRIMARY KEY, shop TEXT NOT NULL, outcome TEXT NOT NULL,
            note TEXT NOT NULL, created_at INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0,
            attempts INTEGER NOT NULL DEFAULT 0, next_at INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("CREATE INDEX visits_created ON visits(created_at)")
        db.execSQL("CREATE INDEX visits_queue ON visits(synced, next_at)")
        // The stub accepts an idempotency key (the visit ID).
        db.execSQL("""CREATE TABLE received (
            id TEXT PRIMARY KEY, shop TEXT NOT NULL, outcome TEXT NOT NULL,
            note TEXT NOT NULL, created_at INTEGER NOT NULL)""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing migration from $oldVersion to $newVersion")
    }

    fun save(shop: String, outcome: String, note: String, now: Long) {
        val values = ContentValues().apply {
            put("id", UUID.randomUUID().toString())
            put("shop", shop); put("outcome", outcome); put("note", note); put("created_at", now)
        }
        writableDatabase.insertOrThrow("visits", null, values)
    }

    private fun Cursor.visit() = Visit(
        getString(getColumnIndexOrThrow("id")), getString(getColumnIndexOrThrow("shop")),
        getString(getColumnIndexOrThrow("outcome")), getString(getColumnIndexOrThrow("note")),
        getLong(getColumnIndexOrThrow("created_at")), getInt(getColumnIndexOrThrow("synced")) == 1,
        getInt(getColumnIndexOrThrow("attempts")), getLong(getColumnIndexOrThrow("next_at"))
    )

    private fun query(where: String, args: Array<String>): List<Visit> =
        readableDatabase.query("visits", null, where, args, null, null, "created_at DESC, id DESC")
            .use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.visit()) } }

    fun between(start: Long, end: Long) =
        query("created_at >= ? AND created_at < ?", arrayOf(start.toString(), end.toString()))

    override fun due(now: Long) = query("synced = 0 AND next_at <= ?", arrayOf(now.toString()))

    override fun failed(visit: Visit, now: Long) {
        val attempts = visit.attempts + 1
        writableDatabase.update("visits", ContentValues().apply {
            put("attempts", attempts)
            put("next_at", SyncPolicy.nextAttemptAt(now, attempts))
        }, "id = ? AND synced = 0", arrayOf(visit.id))
    }

    /** Local endpoint. First delivery fails deliberately so retry is observable. */
    override fun deliver(visit: Visit) {
        if (visit.attempts == 0) throw java.io.IOException("Simulated endpoint unavailable")
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict("received", null, ContentValues().apply {
                put("id", visit.id); put("shop", visit.shop); put("outcome", visit.outcome)
                put("note", visit.note); put("created_at", visit.createdAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            db.update("visits", ContentValues().apply { put("synced", 1); put("next_at", 0) },
                "id = ?", arrayOf(visit.id))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}
