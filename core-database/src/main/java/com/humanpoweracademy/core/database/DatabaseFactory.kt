package com.humanpoweracademy.core.database

import android.content.Context
import androidx.room.Room
import com.humanpoweracademy.core.database.migration.DatabaseMigrations

object DatabaseFactory {
  const val DATABASE_NAME = "human_power_academy.db"

  fun create(context: Context): HumanPowerDatabase =
    Room.databaseBuilder(
        context.applicationContext,
        HumanPowerDatabase::class.java,
        DATABASE_NAME,
      )
      .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
      .build()
}
