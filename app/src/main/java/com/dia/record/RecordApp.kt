package com.dia.record

import android.app.Application
import android.content.Context
import com.dia.record.data.Library
import com.dia.record.data.SettingsStore

class RecordApp : Application() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(AppLocale.wrap(base))

    override fun onCreate() {
        super.onCreate()
        library = Library(this)
        settings = SettingsStore(this)
    }

    companion object {
        lateinit var library: Library
            internal set // internal: тесты подставляют свои экземпляры
        lateinit var settings: SettingsStore
            internal set // internal: тесты подставляют свои экземпляры
    }
}
