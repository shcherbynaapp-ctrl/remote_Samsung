package app.remo.tv

import android.app.Application
import android.provider.Settings.Secure
import app.remo.tv.data.DeviceStore
import app.remo.tv.data.SettingsStore
import app.remo.tv.ir.IrRemote
import app.remo.tv.net.ConnectionManager
import app.remo.tv.net.Discovery

class RemoApp : Application() {
    lateinit var settings: SettingsStore
        private set
    lateinit var devices: DeviceStore
        private set
    lateinit var ir: IrRemote
        private set
    lateinit var connection: ConnectionManager
        private set
    lateinit var discovery: Discovery
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        app.remo.tv.util.I18n.init(this)
        settings = SettingsStore(this)
        app.remo.tv.util.I18n.set(settings.value.language ?: app.remo.tv.util.I18n.systemDefault())
        devices = DeviceStore(this)
        ir = IrRemote(this)
        discovery = Discovery(this)
        @Suppress("HardwareIds")
        val id = Secure.getString(contentResolver, Secure.ANDROID_ID) ?: "remo"
        connection = ConnectionManager(devices, settings, ir, remoteId = "remo-$id")
    }

    companion object {
        lateinit var instance: RemoApp
            private set
    }
}
