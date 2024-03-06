package com.goog.libcache.components

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper

abstract class BaseSQLHelper(c: Context, version: Int = 1,dbName:String) : SQLiteOpenHelper(c, dbName, null, version) {
}