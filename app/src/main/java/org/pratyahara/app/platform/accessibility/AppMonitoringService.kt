package org.pratyahara.app.platform.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.pratyahara.app.data.repository.ScheduleRestrictionEvaluator
import org.pratyahara.app.BlockedAppActivity
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.repository.FocusSessionRepository
import java.util.ArrayDeque

class AppMonitoringService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var blockedPackages: Set<String> = emptySet()

    @Volatile
    private var instagramReelsEnabled = false

    @Volatile
    private var youtubeShortsEnabled = false

    private var lastLaunchedPackage: String? = null
    private var suppressedPackage: String? = null
    private val lastFeatureCheckAt = mutableMapOf<String, Long>()

    private val mainHandler = Handler(Looper.getMainLooper())

    private var featureOverlayVisible = false
    private var featureOverlayView: View? = null
    private var featureOverlayPackage: String? = null
    private var noticeView: View? = null
    private val hideNotice = Runnable { removeNotice() }

    override fun onServiceConnected() {
        super.onServiceConnected()

        activeService = this

        setServiceInfo(
            AccessibilityServiceInfo().apply {
                eventTypes =
                    AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_SCROLLED

                feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
                notificationTimeout = 100

                flags =
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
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
                focusRepository.activeSession,
                database.blockerSettingsDao().observeSettings(),
                database.focusScheduleDao().observeSchedules(),
                flow {
                    while (true) {
                        emit(Unit)
                        delay(15_000L)
                    }
                }
            ) { packages, session, settings, schedules, _ ->
                val now = System.currentTimeMillis()
                val manualSessionActive =
                    session?.endsAtEpochMillis?.let { it > now } == true

                val scheduled =
                    ScheduleRestrictionEvaluator.evaluate(schedules)

                MonitoringState(
                    blockedPackages =
                        (if (manualSessionActive) packages.toSet() else emptySet()) +
                            scheduled.blockedPackages,

                    instagramReelsEnabled =
                        (manualSessionActive &&
                            (settings?.instagramReelsEnabled ?: false)) ||
                            scheduled.instagramReelsEnabled,

                    youtubeShortsEnabled =
                        (manualSessionActive &&
                            (settings?.youtubeShortsEnabled ?: false)) ||
                            scheduled.youtubeShortsEnabled
                )
            }.collect { state ->
                blockedPackages = state.blockedPackages
                instagramReelsEnabled = state.instagramReelsEnabled
                youtubeShortsEnabled = state.youtubeShortsEnabled

                Log.d(
                    TAG,
                    "Settings updated: blockedApps=${state.blockedPackages.size}, " +
                        "reels=${state.instagramReelsEnabled}, " +
                        "shorts=${state.youtubeShortsEnabled}"
                )

                if (featureOverlayVisible &&
                    ((featureOverlayPackage == INSTAGRAM_PACKAGE && !state.instagramReelsEnabled) ||
                     (featureOverlayPackage == YOUTUBE_PACKAGE && !state.youtubeShortsEnabled))
                ) {
                    mainHandler.post { removeFeatureOverlay() }
                }
            }
        }

        Log.d(TAG, "Accessibility monitoring connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: return

        if (packageName == applicationContext.packageName) return

        // Remove the feature overlay when its app is no longer foreground.
        if (featureOverlayVisible && packageName != featureOverlayPackage) {
            removeFeatureOverlay()
        }

        if (packageName != lastLaunchedPackage) {
            lastLaunchedPackage = null
        }

        // Full-app blocking always takes priority.
        if (packageName in blockedPackages) {
            if (featureOverlayVisible) removeFeatureOverlay()

            if (isWindowEvent(event.eventType) &&
                lastLaunchedPackage != packageName
            ) {
                launchBlockingScreen(packageName)
            }
            return
        }

        val featureEnabled = when (packageName) {
            INSTAGRAM_PACKAGE -> instagramReelsEnabled
            YOUTUBE_PACKAGE -> youtubeShortsEnabled
            else -> false
        }

        if (!featureEnabled) {
            if (featureOverlayVisible) removeFeatureOverlay()

            if (suppressedPackage == packageName) {
                suppressedPackage = null
            }
            return
        }

        if (!isFeatureCheckEvent(event.eventType)) return

        // Do not repeatedly inspect content while the feature overlay is visible.
        if (featureOverlayVisible) return

        // After Back, wait until the actual player disappears.
        if (suppressedPackage == packageName) {
            if (!isRestrictedContentOpen(packageName)) {
                Log.d(TAG, "Restricted player closed: $packageName")
                suppressedPackage = null
                lastLaunchedPackage = null
            }
            return
        }

        if (lastLaunchedPackage == packageName) return

        val now = System.currentTimeMillis()
        val lastCheck = lastFeatureCheckAt[packageName] ?: 0L

        if (now - lastCheck < FEATURE_CHECK_INTERVAL_MS) return
        lastFeatureCheckAt[packageName] = now

        if (isRestrictedContentOpen(packageName)) {
            Log.d(TAG, "Restricted content detected: $packageName")

            exitRestrictedContent(packageName)
        }
    }

    private fun exitRestrictedContent(packageName: String) {
        val tappedHome = clickHomeTab(packageName)
        val success = tappedHome || performGlobalAction(GLOBAL_ACTION_BACK)
        Log.d(TAG, "Exit $packageName: homeTab=$tappedHome success=$success")

        val name = if (packageName == INSTAGRAM_PACKAGE) "Reels" else "Shorts"
        showNotice(name)
    }

    private fun clickHomeTab(packageName: String): Boolean {
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != packageName) return false

        val tabs = if (packageName == INSTAGRAM_PACKAGE) {
            root.findAccessibilityNodeInfosByViewId("$INSTAGRAM_PACKAGE:id/feed_tab")
        } else {
            root.findAccessibilityNodeInfosByText("Home")
                .filter { it.contentDescription?.toString() == "Home" }
        }

        return tabs.any {
            it.isVisibleToUser && it.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun showNotice(name: String) {
        removeNotice()

        val card = TextView(this).apply {
            text = "You can't access $name right now.\nBlocking is on. Stay focused."
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(18), dp(24), dp(18))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.rgb(36, 76, 59))
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }

        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).addView(card, params)
            noticeView = card
            mainHandler.postDelayed(hideNotice, 3_000L)
            Log.d(TAG, "Notice shown for $name")
        } catch (exception: Exception) {
            Log.w(TAG, "Could not show notice", exception)
        }
    }

    private fun removeNotice() {
        mainHandler.removeCallbacks(hideNotice)
        noticeView?.let {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it)
        }
        noticeView = null
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!featureOverlayVisible ||
            event.keyCode != KeyEvent.KEYCODE_BACK
        ) {
            return false
        }

        if (event.action == KeyEvent.ACTION_UP) {
            closeFeatureContent()
        }

        // Consume both key-down and key-up while the overlay is visible.
        return true
    }

    private fun isRestrictedContentOpen(packageName: String): Boolean {
        val root = try {
            rootInActiveWindow
        } catch (exception: Exception) {
            Log.w(TAG, "Could not access accessibility window", exception)
            return false
        } ?: return false

        var instagramPagerFound = false
        var instagramMediaFound = false
        var youtubeShortsPlayerFound = false

        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)

        var visited = 0
        var mediaDebugCount = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

            if (node.isVisibleToUser && hasVisibleBounds(node) &&
                mediaDebugCount < 40
            ) {
                val description = node.contentDescription?.toString().orEmpty()
                val text = node.text?.toString().orEmpty()
                val className = node.className?.toString().orEmpty()
                val viewId = node.viewIdResourceName.orEmpty()

                if (node.isClickable || node.isCheckable ||
                    description.isNotBlank() || text.isNotBlank()
                ) {
                    Log.d(
                        TAG,
                        "MEDIA_NODE package=$packageName " +
                            "class=$className clickable=${node.isClickable} " +
                            "checkable=${node.isCheckable} " +
                            "description=$description text=$text viewId=$viewId"
                    )
                    mediaDebugCount++
                }
            }

            if (node.isVisibleToUser && hasVisibleBounds(node)) {
                val id = node.viewIdResourceName

                when (packageName) {
                    INSTAGRAM_PACKAGE -> {
                        if (id ==
                            "$INSTAGRAM_PACKAGE:id/clips_viewer_view_pager"
                        ) {
                            instagramPagerFound = true
                        }

                        if (id ==
                                "$INSTAGRAM_PACKAGE:id/clips_media_component" ||
                            id ==
                                "$INSTAGRAM_PACKAGE:id/clips_video_container"
                        ) {
                            instagramMediaFound = true
                        }
                    }

                    YOUTUBE_PACKAGE -> {
                        if (id ==
                            "$YOUTUBE_PACKAGE:id/reel_player_page_container"
                        ) {
                            youtubeShortsPlayerFound = true
                        }
                    }
                }
            }

            if (depth >= MAX_DEPTH) continue

            for (index in 0 until node.childCount) {
                val child = try {
                    node.getChild(index)
                } catch (_: Exception) {
                    null
                } ?: continue

                queue.addLast(child to depth + 1)
            }
        }

        return when (packageName) {
            INSTAGRAM_PACKAGE ->
                instagramPagerFound && instagramMediaFound

            YOUTUBE_PACKAGE ->
                youtubeShortsPlayerFound

            else -> false
        }
    }

    private fun hasVisibleBounds(node: AccessibilityNodeInfo): Boolean {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        return !bounds.isEmpty
    }


    private fun pauseRestrictedPlayback() {
        val audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        audioManager.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
        )

        audioManager.dispatchMediaKeyEvent(
            KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
        )

        Log.d(TAG, "Sent media pause command to active media session")
    }

    private fun showFeatureOverlay(packageName: String) {
        if (featureOverlayVisible) return

        val windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(16, 17, 20))
            isFocusable = true
            isFocusableInTouchMode = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }

        fun makeText(
            value: String,
            size: Float,
            color: Int,
            bold: Boolean = false
        ): TextView {
            return TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, Typeface.BOLD)
            }
        }

        content.addView(
            makeText("प", 42f, Color.rgb(130, 190, 170), true),
            centeredParams()
        )

        content.addView(
            makeText("Stay focused", 27f, Color.WHITE, true).apply {
                setPadding(0, dp(28), 0, 0)
            },
            centeredParams()
        )

        content.addView(
            makeText(
                if (packageName == INSTAGRAM_PACKAGE) {
                    "Instagram Reels are unavailable during your focus session."
                } else {
                    "YouTube Shorts are unavailable during your focus session."
                },
                15f,
                Color.LTGRAY
            ).apply {
                setPadding(0, dp(12), 0, 0)
            },
            centeredParams()
        )

        val closeButton = TextView(this).apply {
            text = if (packageName == INSTAGRAM_PACKAGE) "Close Reel" else "Close Short"
            textSize = 15f
            setTextColor(Color.rgb(16, 17, 20))
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(28), dp(14), dp(28), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(Color.WHITE)
            }
            isClickable = true
            isFocusable = true
            contentDescription = if (packageName == INSTAGRAM_PACKAGE) {
                "Close Instagram Reel"
            } else {
                "Close YouTube Short"
            }
            setOnClickListener { closeFeatureContent() }
        }

        val buttonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
            topMargin = dp(32)
        }

        content.addView(closeButton, buttonParams)

        root.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "Pratyahara feature blocker"
        }

        try {
            windowManager.addView(root, layoutParams)

            featureOverlayView = root
            featureOverlayPackage = packageName
            featureOverlayVisible = true

            root.requestFocus()
            pauseRestrictedPlayback()

            Log.d(TAG, "Feature blocking overlay displayed for $packageName")
        } catch (exception: Exception) {
            featureOverlayView = null
            featureOverlayVisible = false
            Log.e(TAG, "Could not display YouTube overlay", exception)
        }
    }

    private fun centeredParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun closeFeatureContent() {
        if (!featureOverlayVisible) return

        val packageName = featureOverlayPackage ?: return

        suppressedPackage = packageName
        lastLaunchedPackage = null

        pauseRestrictedPlayback()
        removeFeatureOverlay()

        mainHandler.postDelayed({
            if (activeService === this && suppressedPackage == packageName) {
                val performed = performGlobalAction(GLOBAL_ACTION_BACK)
                Log.d(TAG, "Feature close action for $packageName: success=$performed")
            }
        }, BACK_ACTION_DELAY_MS)
    }

    private fun removeFeatureOverlay() {
        val view = featureOverlayView
        featureOverlayView = null
        featureOverlayVisible = false
        featureOverlayPackage = null

        if (view != null) {
            try {
                val windowManager =
                    getSystemService(WINDOW_SERVICE) as WindowManager
                windowManager.removeView(view)
            } catch (exception: Exception) {
                Log.w(TAG, "Could not remove YouTube overlay", exception)
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun launchBlockingScreen(packageName: String) {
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
                BlockedAppActivity.EXTRA_BLOCKED_PACKAGE,
                packageName
            )
        }

        try {
            startActivity(intent)

            Log.d(
                TAG,
                "Blocking screen launched: package=$packageName"
            )
        } catch (exception: Exception) {
            lastLaunchedPackage = null
            Log.e(TAG, "Could not launch blocking screen", exception)
        }
    }

    private fun isWindowEvent(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
    }

    private fun isFeatureCheckEvent(eventType: Int): Boolean {
        return isWindowEvent(eventType) ||
            eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
    }

    override fun onInterrupt() {
        removeNotice()
        removeFeatureOverlay()
        Log.d(TAG, "Accessibility monitoring interrupted")
    }

    override fun onDestroy() {
        removeNotice()
        removeFeatureOverlay()

        if (activeService === this) {
            activeService = null
        }

        serviceScope?.cancel()
        serviceScope = null

        super.onDestroy()
    }

    private data class MonitoringState(
        val blockedPackages: Set<String>,
        val instagramReelsEnabled: Boolean,
        val youtubeShortsEnabled: Boolean
    )

    companion object {
        private const val TAG = "PratyaharaAccess"

        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

        private const val FEATURE_CHECK_INTERVAL_MS = 1200L
        private const val BACK_ACTION_DELAY_MS = 250L
        private const val MAX_NODES = 250
        private const val MAX_DEPTH = 15

        @Volatile
        private var activeService: AppMonitoringService? = null

        fun isRestrictionActive(packageName: String): Boolean {
            val service = activeService ?: return false
            return packageName in service.blockedPackages
        }

    }
}
