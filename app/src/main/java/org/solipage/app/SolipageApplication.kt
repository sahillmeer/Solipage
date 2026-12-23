package org.solipage.app

import android.app.Application
import org.solipage.app.data.db.SolipageDatabase
import org.solipage.app.data.prefs.AppPreferences
import org.solipage.app.data.repository.SolipageRepository

class SolipageApplication : Application() {
    val database: SolipageDatabase by lazy { SolipageDatabase.getInstance(this) }
    val repository: SolipageRepository by lazy { SolipageRepository(database) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
}
