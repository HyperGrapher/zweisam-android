package com.hypergrapher.zweisam

import android.app.Application
import com.hypergrapher.zweisam.crash.CrashReport

class App : Application() {
    /** Tests put their own one here before they open the activity. */
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        CrashReport.install(this)
        container = AppContainer(this)
        container.start()
    }
}
