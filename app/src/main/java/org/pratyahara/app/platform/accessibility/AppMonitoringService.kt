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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.pratyahara.app.BlockedAppActivity
import org.pratyahara.app.data.local.PratyaharaDatabase
import org.pratyahara.app.data.repository.FocusSessionRepository
import java.util.ArrayDeque

class AppMonitoringService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var blockedPackages: Set<String> = emptySet()

    @Volatile
    private var activeSessionEndsAt: Long? = null

    @Volatile
    private var instagramReelsEnabled = false

    @Volatile
    private var youtubeShortsEnabled = false

    private var lastLaunchedPackage: String? = null
    private var suppressedPackage: String? = null
    private val lastFeatureCheckAt = mutableMapOf<String, Long>()

    private val mainHandler = Handler(Looper.getMainLooper())

    private var youtubeOverlayVisible = false
    private var youtubeOverlayView: View? = null
    private var youtubeOverlayTimerView: TextView? = null
    private var youtubeOverlayTimer: Runnable? = null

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
                database.blockerSettingsDao().observeSettings()
            ) { packages, session, settings ->
                MonitoringState(
                    blockedPackages = packages.toSet(),
                    sessionEndsAt = session?.endsAtEpochMillis,
                    instagramReelsEnabled =
                        settings?.instagramReelsEnabled ?: false,
                    youtubeShortsEnabled =
                        settings?.youtubeShortsEnabled ?: false
                )
            }.collect { state ->
                blockedPackages = state.blockedPackages
                activeSessionEndsAt = state.sessionEndsAt
                instagramReelsEnabled = state.instagramReelsEnabled
                youtubeShortsEnabled = state.youtubeShortsEnabled

                Log.d(
                    TAG,
                    "Settings updated: blockedApps=${state.blockedPackages.size}, " +
                        "reels=${state.instagramReelsEnabled}, " +
                        "shorts=${state.youtubeShortsEnabled}"
                )

                if (!state.youtubeShortsEnabled && youtubeOverlayVisible) {
                    mainHandler.post { removeYoutubeOverlay() }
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

        // Remove the YouTube overlay when the user leaves YouTube.
        if (youtubeOverlayVisible && packageName != YOUTUBE_PACKAGE) {
            removeYoutubeOverlay()
        }

        if (packageName != lastLaunchedPackage) {
            lastLaunchedPackage = null
        }

        val sessionEndsAt = activeSessionEndsAt

        if (sessionEndsAt == null ||
            sessionEndsAt <= System.currentTimeMillis()
        ) {
            if (youtubeOverlayVisible) removeYoutubeOverlay()
            lastLaunchedPackage = null
            suppressedPackage = null
            return
        }

        // Full-app blocking always takes priority.
        if (packageName in blockedPackages) {
            if (youtubeOverlayVisible) removeYoutubeOverlay()

            if (isWindowEvent(event.eventType) &&
                lastLaunchedPackage != packageName
            ) {
                launchBlockingScreen(
                    packageName = packageName,
                    sessionEndsAt = sessionEndsAt,
                    featureBlocked = false
                )
            }
            return
        }

        val featureEnabled = when (packageName) {
            INSTAGRAM_PACKAGE -> instagramReelsEnabled
            YOUTUBE_PACKAGE -> youtubeShortsEnabled
            else -> false
        }

        if (!featureEnabled) {
            if (youtubeOverlayVisible) removeYoutubeOverlay()

            if (suppressedPackage == packageName) {
                suppressedPackage = null
            }
            return
        }

        if (!isFeatureCheckEvent(event.eventType)) return

        // Do not repeatedly inspect the player while its overlay is visible.
        if (packageName == YOUTUBE_PACKAGE && youtubeOverlayVisible) {
            return
        }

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

            if (packageName == YOUTUBE_PACKAGE) {
                showYoutubeOverlay(sessionEndsAt)
            } else {
                launchBlockingScreen(
                    packageName = packageName,
                    sessionEndsAt = sessionEndsAt,
                    featureBlocked = true
                )
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!youtubeOverlayVisible ||
            event.keyCode != KeyEvent.KEYCODE_BACK
        ) {
            return false
        }

        if (event.action == KeyEvent.ACTION_UP) {
            closeYoutubeShorts()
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

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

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


    private fun pauseYoutubePlayback() {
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

    private fun showYoutubeOverlay(sessionEndsAt: Long) {
        if (youtubeOverlayVisible) return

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
                "YouTube Shorts are unavailable during your focus session.",
                15f,
                Color.LTGRAY
            ).apply {
                setPadding(0, dp(12), 0, 0)
            },
            centeredParams()
        )

        val timerView = makeText(
            "",
            42f,
            Color.rgb(130, 190, 170)
        ).apply {
            setPadding(0, dp(32), 0, 0)
        }

        content.addView(timerView, centeredParams())

        val closeButton = TextView(this).apply {
            text = "Close Short"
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
            contentDescription = "Close the YouTube Short"
            setOnClickListener { closeYoutubeShorts() }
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
            title = "Pratyahara Shorts blocker"
        }

        try {
            windowManager.addView(root, layoutParams)

            youtubeOverlayView = root
            youtubeOverlayTimerView = timerView
            youtubeOverlayVisible = true

            root.requestFocus()
            pauseYoutubePlayback()
            startYoutubeOverlayTimer(sessionEndsAt)

            Log.d(TAG, "YouTube Shorts accessibility overlay displayed")
        } catch (exception: Exception) {
            youtubeOverlayView = null
            youtubeOverlayTimerView = null
            youtubeOverlayVisible = false
            Log.e(TAG, "Could not display YouTube overlay", exception)
        }
    }

    private fun centeredParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun startYoutubeOverlayTimer(sessionEndsAt: Long) {
        val timerView = youtubeOverlayTimerView ?: return

        val timer = object : Runnable {
            override fun run() {
                if (!youtubeOverlayVisible) return

                val remaining =
                    sessionEndsAt - System.currentTimeMillis()

                if (remaining <= 0L) {
                    Log.d(TAG, "Focus session expired; removing YouTube overlay")
                    removeYoutubeOverlay()
                    suppressedPackage = null
                    lastLaunchedPackage = null
                    return
                }

                val seconds = (remaining + 999L) / 1000L
                timerView.text = "%02d:%02d".format(
                    seconds / 60,
                    seconds % 60
                )

                mainHandler.postDelayed(this, 1000L)
            }
        }

        youtubeOverlayTimer = timer
        mainHandler.post(timer)
    }

    private fun closeYoutubeShorts() {
        if (!youtubeOverlayVisible) return

        suppressedPackage = YOUTUBE_PACKAGE
        lastLaunchedPackage = null

        removeYoutubeOverlay()

        mainHandler.postDelayed({
            if (activeService === this &&
                suppressedPackage == YOUTUBE_PACKAGE
            ) {
                val performed =
                    performGlobalAction(GLOBAL_ACTION_BACK)

                Log.d(
                    TAG,
                    "YouTube Shorts close action: success=$performed"
                )
            }
        }, BACK_ACTION_DELAY_MS)
    }

    private fun removeYoutubeOverlay() {
        youtubeOverlayTimer?.let {
            mainHandler.removeCallbacks(it)
        }
        youtubeOverlayTimer = null

        val view = youtubeOverlayView
        youtubeOverlayView = null
        youtubeOverlayTimerView = null
        youtubeOverlayVisible = false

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

    private fun launchBlockingScreen(
        packageName: String,
        sessionEndsAt: Long,
        featureBlocked: Boolean
    ) {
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
                sessionEndsAt
            )

            putExtra(
                BlockedAppActivity.EXTRA_FEATURE_BLOCKED,
                featureBlocked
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
                "Blocking screen launched: package=$packageName, " +
                    "featureBlocked=$featureBlocked"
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
        removeYoutubeOverlay()
        Log.d(TAG, "Accessibility monitoring interrupted")
    }

    override fun onDestroy() {
        removeYoutubeOverlay()

        if (activeService === this) {
            activeService = null
        }

        serviceScope?.cancel()
        serviceScope = null

        super.onDestroy()
    }

    private data class MonitoringState(
        val blockedPackages: Set<String>,
        val sessionEndsAt: Long?,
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

        fun closeRestrictedContent(packageName: String) {
            val service = activeService ?: return

            if (packageName != INSTAGRAM_PACKAGE) return

            service.suppressedPackage = packageName
            service.lastLaunchedPackage = null

            Handler(Looper.getMainLooper()).postDelayed({
                if (activeService === service &&
                    service.suppressedPackage == packageName
                ) {
                    val performed =
                        service.performGlobalAction(GLOBAL_ACTION_BACK)

                    Log.d(
                        TAG,
                        "Back action for $packageName: success=$performed"
                    )
                }
            }, BACK_ACTION_DELAY_MS)
        }
    }
}
