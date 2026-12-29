package com.uchihavpn.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import libXray.DialerController
import libXray.LibXray
import com.uchihavpn.R

class XrayVpnService : VpnService() {
    private var tunInterface: android.os.ParcelFileDescriptor? = null
    private var dialerController: DialerController? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startEngine(intent.getStringExtra(EXTRA_XRAY_JSON))
            ACTION_STOP -> { stopEngine(); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startEngine(rawConfig: String?) {
        if (rawConfig.isNullOrBlank()) {
            broadcastStatus("Failed", "No approved Xray configuration is available.")
            stopSelf()
            return
        }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Connecting securely"))
        broadcastStatus("Connecting", null)
        stopEngine()

        val validation = XrayEngine.validate(rawConfig)
        if (validation.isFailure) {
            broadcastStatus("Failed", validation.exceptionOrNull()?.message ?: "Xray rejected the configuration.")
            stopSelf()
            return
        }

        val tun = Builder()
            .setSession("Nexora VPN")
            .setMtu(1500)
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .establish()

        if (tun == null) {
            broadcastStatus("Failed", "Android could not create the secure tunnel.")
            stopSelf()
            return
        }
        tunInterface = tun

        val controller = object : DialerController {
            override fun protectFd(fd: Long): Boolean = protect(fd.toInt())
        }
        dialerController = controller
        LibXray.registerDialerController(controller)

        val configWithTunFd = runCatching { XrayEngine.withTunFileDescriptor(rawConfig, tun.fd) }.getOrElse {
            broadcastStatus("Failed", "The approved configuration could not be prepared.")
            stopEngine(); stopSelf(); return
        }

        val started = XrayEngine.start(configWithTunFd)
        if (started.isFailure) {
            broadcastStatus("Failed", started.exceptionOrNull()?.message ?: "Xray failed to start.")
            stopEngine(); stopSelf()
        } else {
            updateNotification("Nexora VPN connected")
            broadcastStatus("Connected", null)
        }
    }

    private fun stopEngine() {
        XrayEngine.stop()
        LibXray.registerDialerController(null)
        dialerController = null
        tunInterface?.close()
        tunInterface = null
    }

    override fun onDestroy() {
        stopEngine()
        broadcastStatus("Disconnected", null)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Nexora VPN", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification = Notification.Builder(this, CHANNEL_ID)
        .setContentTitle("Nexora VPN")
        .setContentText(text)
        .setSmallIcon(R.drawable.nexora_vpn_icon)
        .setOngoing(true)
        .build()

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun broadcastStatus(status: String, error: String?) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_STATUS, status).apply {
            if (error != null) putExtra(EXTRA_ERROR, error)
        })
    }

    companion object {
        const val ACTION_START = "com.nexora.vpn.action.START_XRAY"
        const val ACTION_STOP = "com.nexora.vpn.action.STOP_XRAY"
        const val ACTION_STATUS = "com.nexora.vpn.action.STATUS"
        const val EXTRA_XRAY_JSON = "com.nexora.vpn.extra.XRAY_JSON"
        const val EXTRA_STATUS = "com.nexora.vpn.extra.STATUS"
        const val EXTRA_ERROR = "com.nexora.vpn.extra.ERROR"
        private const val CHANNEL_ID = "nexora_vpn_connection"
        private const val NOTIFICATION_ID = 4101

        fun startIntent(context: Context, xrayJson: String): Intent = Intent(context, XrayVpnService::class.java)
            .setAction(ACTION_START).putExtra(EXTRA_XRAY_JSON, xrayJson)

        fun stopIntent(context: Context): Intent = Intent(context, XrayVpnService::class.java).setAction(ACTION_STOP)
    }
}
