package uz.animem.app

import android.app.Application
import uz.animem.app.crash.AnimemCrashReporter

class AnimemApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AnimemCrashReporter.install(this)
    }
}
