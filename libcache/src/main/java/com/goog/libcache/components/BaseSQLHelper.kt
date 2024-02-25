package com.goog.libcache.components

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper

abstract class BaseSQLHelper(c: Context, version: Int = 1) : SQLiteOpenHelper(c, "CachePro.db", null, version) {
}