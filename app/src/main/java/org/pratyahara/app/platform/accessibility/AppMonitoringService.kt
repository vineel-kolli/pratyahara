package org.pratyahara.app.platform.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.pratyahara.app.BlockedAppActivity
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.repository.FocusSessionRepository

class AppMonitoringService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var blockedPackages: Set<String> = emptySet()

    @Volatile
    private var activeSessionEndsAt: Long? = null

    private var lastLaunchedPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()

        setServiceInfo(
            AccessibilityServiceInfo().apply {
                eventTypes =
                    AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED

                feedbackType =
                    AccessibilityServiceInfo.FEEDBACK_GENERIC

                notificationTimeout = 100
                flags = 0
            }
        )

        val database = PratyaharaDatabase.getInstance(applicationContext)
        val focusRepository =
            FocusSessionRepository(database.focusSessionDao())

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope

        scope.launch {
            combine(
                database.blockedAppDao().observeBlockedPackages(),
                focusRepository.activeSession
            ) { packages, session ->
                packages.toSet() to session?.endsAtEpochMillis
            }.collect { (packages, sessionEndsAt) ->
                blockedPackages = packages
                activeSessionEndsAt = sessionEndsAt

                Log.d(
                    TAG,
                    "State updated: blockedApps=${packages.size}, " +
                        "sessionActive=${sessionEndsAt != null}"
                )
            }
        }

        Log.d(TAG, "Accessibility monitoring connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val packageName = event.packageName?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: return

        // Ignore Pratyāhāra's own screens.
        if (packageName == applicationContext.packageName) {
            return
        }

        // Reset the launch guard after leaving the previously blocked app.
        if (packageName != lastLaunchedPackage) {
            lastLaunchedPackage = null
        }

        val sessionEndsAt = activeSessionEndsAt
        val sessionActive =
            sessionEndsAt != null &&
                sessionEndsAt > System.currentTimeMillis()

        val isSelected = packageName in blockedPackages
        val wouldBlock = sessionActive && isSelected

        Log.d(
            TAG,
            "Foreground: package=$packageName, " +
                "selected=$isSelected, " +
                "sessionActive=$sessionActive, " +
                "wouldBlock=$wouldBlock"
        )

        if (wouldBlock && lastLaunchedPackage != packageName) {
            lastLaunchedPackage = packageName

            val intent = Intent(
                this,
                BlockedAppActivity::class.java
            ).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
                putExtra(
                    BlockedAppActivity.EXTRA_ENDS_AT,
                    sessionEndsAt!!
                )
            }

            try {
                startActivity(intent)
                Log.d(TAG, "Blocking screen launched for $packageName")
            } catch (exception: Exception) {
                lastLaunchedPackage = null
                Log.e(TAG, "Could not launch blocking screen", exception)
            }
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility monitoring interrupted")
    }

    override fun onDestroy() {
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PratyaharaAccess"
    }
}
