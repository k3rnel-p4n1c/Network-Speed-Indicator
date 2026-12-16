package com.networkspeed.indicator.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.PowerManager
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.networkspeed.indicator.data.ColorMode
import com.networkspeed.indicator.data.SpeedConfig
import com.networkspeed.indicator.data.SpeedPreferences
import com.networkspeed.indicator.model.NetworkSpeedMonitor
import com.networkspeed.indicator.model.SpeedFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NetworkSpeedAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var preferences: SpeedPreferences
    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var connectivityManager: ConnectivityManager
    private var wallpaperManager: WallpaperManager? = null

    private val speedMonitor = NetworkSpeedMonitor()

    private var overlayRoot: FrameLayout? = null
    private var topTextView: TextView? = null
    private var bottomTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var samplingJob: Job? = null
    private var recheckJob: Job? = null
    private var currentConfig: SpeedConfig = SpeedConfig()
    private var seenSystemStatusBar = false
    private var isFullscreenHidden = false
    private var isShadeHidden = false
    private var isIdleHidden = false
    private var isInternetConnected = true
    private var lastAppliedColor: Int? = null
    private var lastSystemIconsLeftPx: Int? = null
    private var lastCenterCutoutRightPx: Int? = null
    private var screenReceiverRegistered = false
    private var networkCallbackRegistered = false
    private var lastEventProcessMs = 0L

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateOverlayState()
            val action = intent?.action
            if (action == AudioManager.RINGER_MODE_CHANGED_ACTION ||
                action == NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED
            ) {
                scheduleRecheck()
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            serviceScope.launch {
                isInternetConnected = checkInternetConnected()
                updateOverlayState()
                scheduleRecheck()
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val valid = isValidInternetCapabilities(networkCapabilities)
            serviceScope.launch {
                if (valid != isInternetConnected) {
                    isInternetConnected = valid
                }
                updateOverlayState()
                scheduleRecheck()
            }
        }

        override fun onLost(network: Network) {
            serviceScope.launch {
                isInternetConnected = checkInternetConnected(excludingNetwork = network)
                updateOverlayState()
                scheduleRecheck()
            }
        }

        override fun onUnavailable() {
            serviceScope.launch {
                isInternetConnected = false
                updateOverlayState()
                scheduleRecheck()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isRunning.value = true

        preferences = SpeedPreferences(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        wallpaperManager = runCatching { WallpaperManager.getInstance(this) }.getOrNull()

        isInternetConnected = checkInternetConnected()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        runCatching {
            registerReceiver(screenStateReceiver, filter, RECEIVER_NOT_EXPORTED)
            screenReceiverRegistered = true
        }

        createOverlayView()
        currentConfig = preferences.config.value
        applyConfigToView(currentConfig)
        startSamplingLoop()

        serviceScope.launch {
            preferences.config.collect { updated ->
                val intervalChanged = updated.updateIntervalMs != currentConfig.updateIntervalMs
                currentConfig = updated
                applyConfigToView(updated)
                updateOverlayState()
                if (intervalChanged) {
                    startSamplingLoop()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::preferences.isInitialized || event == null) return

        val eventType = event.eventType
        val pkg = event.packageName?.toString()

        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && pkg != SYSTEM_UI_PACKAGE) {
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            nowMs - lastEventProcessMs < EVENT_THROTTLE_MS
        ) {
            scheduleRecheck()
            return
        }
        lastEventProcessMs = nowMs

        updateOverlayState()
        if (pkg == SYSTEM_UI_PACKAGE || eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            scheduleRecheck()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::windowManager.isInitialized) return
        applyConfigToView(currentConfig)
        updateOverlayState()
    }

    override fun onInterrupt() {
        removeOverlayView()
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        samplingJob?.cancel()
        recheckJob?.cancel()
        serviceScope.cancel()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenStateReceiver) }
            screenReceiverRegistered = false
        }
        if (networkCallbackRegistered) {
            runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
        if (::preferences.isInitialized) {
            preferences.unregister()
        }
        removeOverlayView()
    }

    private fun scheduleRecheck() {
        if (recheckJob?.isActive == true) return
        recheckJob = serviceScope.launch {
            delay(120L)
            lastEventProcessMs = SystemClock.elapsedRealtime()
            updateOverlayState()
        }
    }

    private fun createOverlayView() {
        if (overlayRoot != null) return

        val topView = createSpeedTextView()
        val bottomView = createSpeedTextView()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            addView(topView)
            addView(bottomView)
        }

        val root = FrameLayout(this).apply {
            addView(
                container,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                )
            )
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            getStatusBarHeightPx(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        topTextView = topView
        bottomTextView = bottomView
        overlayRoot = root
        layoutParams = params

        runCatching {
            windowManager.addView(root, params)
        }
    }

    private fun createSpeedTextView(): TextView {
        return TextView(this).apply {
            includeFontPadding = false
            maxLines = 1
            gravity = Gravity.END
            fontFeatureSettings = "tnum"
            setLineSpacing(0f, 0.90f)
        }
    }

    private fun removeOverlayView() {
        overlayRoot?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayRoot = null
        topTextView = null
        bottomTextView = null
        layoutParams = null
    }

    private fun applyConfigToView(config: SpeedConfig) {
        val root = overlayRoot ?: return
        val params = layoutParams ?: return
        val topView = topTextView ?: return
        val bottomView = bottomTextView ?: return

        params.height = getStatusBarHeightPx()
        params.x = resolveTargetRightOffsetPx(
            config = config,
            screenWidth = windowManager.currentWindowMetrics.bounds.width(),
            root = root
        )
        params.y = dpToPx(config.verticalOffsetDp)

        val typeface = Typeface.create(Typeface.SANS_SERIF, config.fontWeight.cssWeight, false)
        listOf(topView, bottomView).forEach { tv ->
            tv.typeface = typeface
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.textSizeSp)
        }

        applyTextColor(config, null)
        if (currentConfig.hideWhenOffline) {
            isInternetConnected = checkInternetConnected()
        }
        updateRootVisibility(root)

        runCatching {
            windowManager.updateViewLayout(root, params)
        }
    }

    private fun startSamplingLoop() {
        samplingJob?.cancel()
        speedMonitor.reset()

        samplingJob = serviceScope.launch {
            while (isActive) {
                val root = overlayRoot
                if (currentConfig.isEnabled && powerManager.isInteractive) {
                    val sample = speedMonitor.sample(currentConfig.updateIntervalMs)
                    isIdleHidden = currentConfig.hideWhenIdle && sample.totalBytesPerSec < 1000L

                    val lines = SpeedFormatter.formatOverlayLines(
                        rxBytesPerSec = sample.rxBytesPerSec,
                        txBytesPerSec = sample.txBytesPerSec,
                        config = currentConfig
                    )
                    topTextView?.text = lines.topLine
                    if (lines.bottomLine != null) {
                        bottomTextView?.visibility = View.VISIBLE
                        bottomTextView?.text = lines.bottomLine
                    } else {
                        bottomTextView?.visibility = View.GONE
                    }

                    if (root != null) {
                        if (currentConfig.hideWhenOffline) {
                            isInternetConnected = checkInternetConnected()
                        }
                        if (currentConfig.autoAlignStatusBar && !isFullscreenHidden && !isShadeHidden) {
                            val currentWindows = runCatching { windows }.getOrNull()
                            val statusBarWin = currentWindows?.let { findStatusBarWindow(it, getStatusBarHeightPx()) }
                            if (statusBarWin != null) {
                                updateAutoAnchorFromStatusBar(
                                    statusBarWin = statusBarWin,
                                    screenWidth = windowManager.currentWindowMetrics.bounds.width(),
                                    root = root
                                )
                            }
                        }
                        if (currentConfig.hideWhenOffline) {
            isInternetConnected = checkInternetConnected()
        }
        updateRootVisibility(root)
                    }
                } else {
                    root?.visibility = View.GONE
                    speedMonitor.reset()
                }
                delay(currentConfig.updateIntervalMs)
            }
        }
    }

    private fun updateOverlayState() {
        val root = overlayRoot ?: return
        val statusBarHeight = getStatusBarHeightPx()
        val screenBounds = windowManager.currentWindowMetrics.bounds
        val screenHeight = screenBounds.height()
        val screenWidth = screenBounds.width()
        val isKeyguardLocked = keyguardManager.isKeyguardLocked

        val currentWindows = runCatching { windows }.getOrNull()

        if (currentWindows != null && currentWindows.isNotEmpty()) {
            val rect = Rect()

            // Hide whenever notification shade (1-swipe) or Quick Settings (2-swipe) is expanded
            isShadeHidden = if (!isKeyguardLocked) {
                currentWindows.any { win ->
                    val pkg = win.root?.packageName?.toString()
                    if (pkg != SYSTEM_UI_PACKAGE) return@any false
                    win.getBoundsInScreen(rect)
                    rect.top <= statusBarHeight &&
                        rect.width() >= (screenWidth * 0.80f).toInt() &&
                        rect.height() >= (screenHeight * 0.35f).toInt()
                }
            } else {
                false
            }

            // Always hide in fullscreen when the system status bar disappears
            val statusBarWin = findStatusBarWindow(currentWindows, statusBarHeight)
            val hasTopSystemBar = statusBarWin != null
            if (hasTopSystemBar) {
                seenSystemStatusBar = true
                if (currentConfig.autoAlignStatusBar) {
                    updateAutoAnchorFromStatusBar(statusBarWin!!, screenWidth, root)
                }
            }
            val hasFullscreenApp = currentWindows.any { win ->
                if (win.type == AccessibilityWindowInfo.TYPE_SYSTEM ||
                    win.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
                ) {
                    return@any false
                }
                win.getBoundsInScreen(rect)
                rect.top <= 2 && rect.bottom >= screenHeight - dpToPx(24f)
            }
            isFullscreenHidden = seenSystemStatusBar && !hasTopSystemBar && hasFullscreenApp

            if (currentConfig.colorMode == ColorMode.AUTO) {
                applyTextColor(currentConfig, currentWindows)
            }
        }

        if (currentConfig.hideWhenOffline) {
            isInternetConnected = checkInternetConnected()
        }
        updateRootVisibility(root)
    }

    private fun updateRootVisibility(root: FrameLayout) {
        val lockedHidden = !currentConfig.showOnLockscreen && keyguardManager.isKeyguardLocked
        val offlineHidden = currentConfig.hideWhenOffline && !isInternetConnected
        val shouldShow = currentConfig.isEnabled &&
            powerManager.isInteractive &&
            !lockedHidden &&
            !offlineHidden &&
            !isShadeHidden &&
            !isFullscreenHidden &&
            !isIdleHidden

        val targetVisibility = if (shouldShow) View.VISIBLE else View.GONE
        if (root.visibility != targetVisibility) {
            root.visibility = targetVisibility
        }
    }

    private fun checkInternetConnected(excludingNetwork: Network? = null): Boolean {
        val active = connectivityManager.activeNetwork ?: return false
        if (active == excludingNetwork) return false
        val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
        return isValidInternetCapabilities(caps)
    }

    private fun isValidInternetCapabilities(caps: NetworkCapabilities): Boolean {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val hasAllowedTransport =
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return hasInternet && isValidated && hasAllowedTransport
    }

    private fun findStatusBarWindow(
        currentWindows: List<AccessibilityWindowInfo>,
        statusBarHeight: Int
    ): AccessibilityWindowInfo? {
        val rect = Rect()
        return currentWindows.firstOrNull { win ->
            if (win.type != AccessibilityWindowInfo.TYPE_SYSTEM) return@firstOrNull false
            win.getBoundsInScreen(rect)
            rect.top <= 4 && rect.height() in 1..(statusBarHeight * 3)
        }
    }

    private fun updateAutoAnchorFromStatusBar(
        statusBarWin: AccessibilityWindowInfo,
        screenWidth: Int,
        root: FrameLayout
    ) {
        val sbRoot = statusBarWin.root ?: return
        val rect = Rect()

        val anchorLeft = readRightClusterLeftPx(sbRoot, screenWidth, rect)
        if (anchorLeft != null) {
            lastSystemIconsLeftPx = anchorLeft
        }

        val cutoutRight = readCenterCutoutRightPx(sbRoot, screenWidth, rect)
        if (cutoutRight != null) {
            lastCenterCutoutRightPx = cutoutRight
        }

        val params = layoutParams ?: return
        val targetX = resolveTargetRightOffsetPx(currentConfig, screenWidth, root)
        if (params.x != targetX) {
            params.x = targetX
            runCatching {
                windowManager.updateViewLayout(root, params)
            }
        }
    }

    private fun readRightClusterLeftPx(
        sbRoot: AccessibilityNodeInfo,
        screenWidth: Int,
        rect: Rect
    ): Int? {
        val minValidLeft = screenWidth / 2
        val itemLefts = mutableListOf<Int>()

        for (id in listOf(ID_STATUS_ICONS, ID_BATTERY)) {
            val nodes = runCatching { sbRoot.findAccessibilityNodeInfosByViewId(id) }.getOrNull().orEmpty()
            for (node in nodes) {
                if (!node.isVisibleToUser) continue
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0 && rect.left > minValidLeft && rect.right <= screenWidth) {
                    itemLefts.add(rect.left)
                }
            }
        }
        if (itemLefts.isNotEmpty()) {
            return itemLefts.minOrNull()
        }

        for (fallbackId in listOf(ID_SYSTEM_ICONS, ID_END_SIDE_CONTENT)) {
            val nodes = runCatching { sbRoot.findAccessibilityNodeInfosByViewId(fallbackId) }.getOrNull().orEmpty()
            for (node in nodes) {
                if (!node.isVisibleToUser) continue
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0 && rect.left > minValidLeft && rect.right <= screenWidth) {
                    return rect.left
                }
            }
        }
        return null
    }

    private fun readCenterCutoutRightPx(
        sbRoot: AccessibilityNodeInfo,
        screenWidth: Int,
        rect: Rect
    ): Int? {
        val nodes = runCatching { sbRoot.findAccessibilityNodeInfosByViewId(ID_CUTOUT_SPACE) }.getOrNull().orEmpty()
        for (node in nodes) {
            node.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.left >= screenWidth / 3 && rect.right <= (screenWidth * 2) / 3) {
                return rect.right
            }
        }
        val topCutout = windowManager.currentWindowMetrics.windowInsets.displayCutout?.boundingRectTop
        if (topCutout != null && !topCutout.isEmpty &&
            topCutout.left >= screenWidth / 3 && topCutout.right <= (screenWidth * 2) / 3
        ) {
            return topCutout.right
        }
        return null
    }

    private fun resolveTargetRightOffsetPx(
        config: SpeedConfig,
        screenWidth: Int,
        root: FrameLayout
    ): Int {
        val minSafeX = getRightCutoutInsetPx()
        if (!config.autoAlignStatusBar) {
            return minSafeX + dpToPx(config.rightOffsetDp)
        }

        val anchorLeft = lastSystemIconsLeftPx ?: return minSafeX + dpToPx(config.rightOffsetDp)
        var targetX = (screenWidth - anchorLeft + dpToPx(config.statusBarGapDp)).coerceAtLeast(minSafeX)

        val centerCutoutRight = lastCenterCutoutRightPx
        if (centerCutoutRight != null && centerCutoutRight in (screenWidth / 3)..((screenWidth * 2) / 3)) {
            val overlayWidth = root.width.takeIf { it > 0 } ?: dpToPx(56f)
            val maxSafeX = (screenWidth - centerCutoutRight - overlayWidth - dpToPx(2f)).coerceAtLeast(0)
            targetX = targetX.coerceAtMost(maxSafeX)
        }
        return targetX
    }

    private fun applyTextColor(config: SpeedConfig, currentWindows: List<AccessibilityWindowInfo>?) {
        val color = when (config.colorMode) {
            ColorMode.WHITE -> COLOR_LIGHT_TEXT
            ColorMode.BLACK -> COLOR_DARK_TEXT
            ColorMode.DYNAMIC_ACCENT -> {
                val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                val resId = if (isNight) {
                    android.R.color.system_accent1_200
                } else {
                    android.R.color.system_accent1_600
                }
                runCatching { getColor(resId) }.getOrDefault(COLOR_LIGHT_TEXT)
            }
            ColorMode.AUTO -> resolveAutoTextColor(currentWindows)
        }

        if (color != lastAppliedColor) {
            lastAppliedColor = color
            topTextView?.setTextColor(color)
            bottomTextView?.setTextColor(color)
        }
    }

    private fun resolveAutoTextColor(currentWindows: List<AccessibilityWindowInfo>?): Int {
        val isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val focusedPkg = runCatching {
            (currentWindows ?: windows).firstOrNull { it.isFocused }?.root?.packageName?.toString()
        }.getOrNull()

        if (focusedPkg == SYSTEM_UI_PACKAGE) {
            return COLOR_LIGHT_TEXT
        }

        if (focusedPkg != null && focusedPkg.contains("launcher", ignoreCase = true)) {
            val hints = runCatching {
                wallpaperManager?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.colorHints ?: 0
            }.getOrDefault(0)
            return if ((hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0) {
                COLOR_DARK_TEXT
            } else {
                COLOR_LIGHT_TEXT
            }
        }

        return if (isNightMode) COLOR_LIGHT_TEXT else COLOR_DARK_TEXT
    }

    private fun getStatusBarHeightPx(): Int {
        val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
        )
        return insets.top.coerceAtLeast(dpToPx(28f))
    }

    private fun getRightCutoutInsetPx(): Int {
        val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.displayCutout()
        )
        return insets.right
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val ID_SYSTEM_ICONS = "com.android.systemui:id/system_icons"
        private const val ID_STATUS_ICONS = "com.android.systemui:id/statusIcons"
        private const val ID_BATTERY = "com.android.systemui:id/battery"
        private const val ID_END_SIDE_CONTENT = "com.android.systemui:id/status_bar_end_side_content"
        private const val ID_CUTOUT_SPACE = "com.android.systemui:id/cutout_space_view"
        private const val EVENT_THROTTLE_MS = 100L
        private const val COLOR_LIGHT_TEXT = 0xF2FFFFFF.toInt()
        private const val COLOR_DARK_TEXT = 0xDE1A1C1E.toInt()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
