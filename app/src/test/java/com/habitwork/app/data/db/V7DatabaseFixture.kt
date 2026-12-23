package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 7 database for the 7 to 8 migration test. */
object V7DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V6DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db.execSQL("ALTER TABLE `habits` ADD COLUMN `iconName` TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE `habits` SET `iconName` = 'star' WHERE `id` = 1")
            db.version = 7
        } finally {
            db.close()
        }
    }
}
