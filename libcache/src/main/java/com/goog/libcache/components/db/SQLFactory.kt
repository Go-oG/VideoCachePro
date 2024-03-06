package com.goog.libcache.components.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.goog.libcache.ProxyCacheServer

object SQLFactory {

    private val helper: SQLHelper = SQLHelper(ProxyCacheServer.context)

    fun insert(tableName: String, values: ContentValues) {
        helper.writableDatabase.insert(tableName, null, values)
    }

    fun query(table: String, columns: Array<String>, selection: String?,
        selectionArgs: Array<String>?, groupBy: String?, having: String?,
        orderBy: String?): Cursor? {
        return helper.readableDatabase.query(table, columns, selection, selectionArgs, groupBy, having, orderBy)
    }

    fun query(sql: String, selectionArgs: Array<String>?): Cursor {
        return helper.readableDatabase.rawQuery(sql, selectionArgs)
    }

    fun delete(table: String, whereClause: String?, whereArgs: Array<String>?) {
        helper.writableDatabase.delete(table, whereClause, whereArgs)
    }

    fun executeSQL(sql: String) {
        helper.writableDatabase.execSQL(sql)
    }


    private class SQLHelper(c: Context) : SQLiteOpenHelper(c, "vproxydb", null, 1) {

        override fun onCreate(db: SQLiteDatabase?) {
        }

        override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
            throw IllegalStateException("Should not be called. There is no any migration")
        }

    }


}
