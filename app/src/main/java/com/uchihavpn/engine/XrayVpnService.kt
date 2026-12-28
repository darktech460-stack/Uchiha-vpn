package com.uchihavpn.engine

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.IBinder
import libXray.DialerController
import libXray.LibXray

/**
 * Android VpnService host for the official libXray engine.
 * It deliberately refuses to start without an administrator-supplied Xray JSON.
 */
class XrayVpnService : VpnService() {
    private var tunInterface: android.os.ParcelFileDescriptor? = null
    private var dialerController: DialerController? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startEngine(intent.getStringExtra(EXTRA_XRAY_JSON))
            ACTION_STOP -> stopEngine()
        }
        return START_NOT_STICKY
    }

    private fun startEngine(rawConfig: String?) {
        if (rawConfig.isNullOrBlank()) {
            stopSelf()
            return
        }

        stopEngine()
        if (XrayEngine.validate(rawConfig).isFailure) {
            stopSelf()
            return
        }

        val tun = Builder()
            .setSession("UCHIHA VPN")
            .setMtu(1500)
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)
            .establish()

        if (tun == null) {
            stopSelf()
            return
        }
        tunInterface = tun

        val controller = object : DialerController {
            override fun protectFd(fd: Long): Boolean = protect(fd.toInt())
        }
        dialerController = controller
        LibXray.registerDialerController(controller)

        val configWithTunFd = runCatching {
            XrayEngine.withTunFileDescriptor(rawConfig, tun.fd)
        }.getOrElse {
            stopEngine()
            return
        }

        if (XrayEngine.start(configWithTunFd).isFailure) {
            stopEngine()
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
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = super.onBind(intent)

    companion object {
        const val ACTION_START = "com.uchihavpn.action.START_XRAY"
        const val ACTION_STOP = "com.uchihavpn.action.STOP_XRAY"
        const val EXTRA_XRAY_JSON = "com.uchihavpn.extra.XRAY_JSON"

        fun startIntent(context: Context, xrayJson: String): Intent =
            Intent(context, XrayVpnService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_XRAY_JSON, xrayJson)

        fun stopIntent(context: Context): Intent =
            Intent(context, XrayVpnService::class.java).setAction(ACTION_STOP)
    }
}
