package com.nikhil.jarvis

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Asli persistent memory (SQLite):
 *  facts = jo aap explicitly "yaad rakho" kehte ho
 *  log   = pichhli baatcheet (last 500 lines)
 *  stats = kaunsa command kitni baar use hua (personalization)
 */
class Memory private constructor(ctx: Context) :
    SQLiteOpenHelper(ctx.applicationContext, "jarvis.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE facts(id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT, ts INTEGER)")
        db.execSQL("CREATE TABLE log(id INTEGER PRIMARY KEY AUTOINCREMENT, role TEXT, text TEXT, ts INTEGER)")
        db.execSQL("CREATE TABLE stats(k TEXT PRIMARY KEY, n INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    companion object {
        @Volatile private var inst: Memory? = null
        fun get(c: Context): Memory = inst ?: synchronized(this) {
            inst ?: Memory(c).also { inst = it }
        }
    }

    fun remember(text: String) {
        writableDatabase.execSQL(
            "INSERT INTO facts(text,ts) VALUES(?,?)", arrayOf<Any>(text, System.currentTimeMillis())
        )
    }

    fun facts(): List<String> {
        val out = ArrayList<String>()
        readableDatabase.rawQuery("SELECT text FROM facts ORDER BY id", null).use {
            while (it.moveToNext()) out.add(it.getString(0))
        }
        return out
    }

    fun forget(keyword: String): Int =
        writableDatabase.delete("facts", "text LIKE ?", arrayOf("%$keyword%"))

    fun clearAll() {
        val db = writableDatabase
        db.delete("facts", null, null)
        db.delete("log", null, null)
        db.delete("stats", null, null)
    }

    fun logTurn(role: String, text: String) {
        val db = writableDatabase
        db.execSQL("INSERT INTO log(role,text,ts) VALUES(?,?,?)", arrayOf<Any>(role, text, System.currentTimeMillis()))
        db.execSQL("DELETE FROM log WHERE id NOT IN (SELECT id FROM log ORDER BY id DESC LIMIT 500)")
    }

    fun recentUserLines(n: Int): List<String> {
        val out = ArrayList<String>()
        readableDatabase.rawQuery(
            "SELECT text FROM log WHERE role='user' ORDER BY id DESC LIMIT $n", null
        ).use { while (it.moveToNext()) out.add(it.getString(0)) }
        return out.reversed()
    }

    fun bump(key: String) {
        val db = writableDatabase
        db.execSQL("INSERT OR IGNORE INTO stats(k,n) VALUES(?,0)", arrayOf<Any>(key))
        db.execSQL("UPDATE stats SET n=n+1 WHERE k=?", arrayOf<Any>(key))
    }

    fun topStats(n: Int): List<String> {
        val out = ArrayList<String>()
        readableDatabase.rawQuery("SELECT k,n FROM stats ORDER BY n DESC LIMIT $n", null).use {
            while (it.moveToNext()) out.add("${it.getString(0)} (${it.getInt(1)}x)")
        }
        return out
    }
}
