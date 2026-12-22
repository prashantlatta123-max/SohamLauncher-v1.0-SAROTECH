package com.sarotech.sohamlauncher.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class SohamNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        activePackages.clear()
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn.isClearable) activePackages.add(sbn.packageName)
            }
        } catch (_: Throwable) {
        }
        onPulseChanged?.invoke()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null && sbn.isClearable) {
            activePackages.add(sbn.packageName)
            onPulseChanged?.invoke()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName
        val stillHas = try {
            activeNotifications?.any { it.packageName == pkg && it.isClearable } == true
        } catch (_: Throwable) {
            false
        }
        if (!stillHas) {
            activePackages.remove(pkg)
            onPulseChanged?.invoke()
        }
    }

    companion object {
        private val activePackages: MutableSet<String> = ConcurrentHashMap.newKeySet()

        @Volatile
        var onPulseChanged: (() -> Unit)? = null

        fun hasActiveNotification(packageName: String): Boolean = activePackages.contains(packageName)
    }
}
