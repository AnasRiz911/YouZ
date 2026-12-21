package me.anasrizz.youz

import android.app.Application
import android.content.res.Configuration

class App : Application() {
    override fun onCreate() { super.onCreate(); CrashLog.install(this); Ui.load(this); Updates.cleanUp(this); Downloader.warmUp(this) }
    override fun onConfigurationChanged(config: Configuration) { super.onConfigurationChanged(config); Ui.load(this) }
}
