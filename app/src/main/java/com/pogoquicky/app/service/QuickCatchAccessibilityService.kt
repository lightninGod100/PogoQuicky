package com.pogoquicky.app.service

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import com.pogoquicky.app.data.QuickyPrefs
import com.pogoquicky.app.gesture.QuickCatchEngine
import com.pogoquicky.app.overlay.OverlayController

class QuickCatchAccessibilityService : AccessibilityService() {

    private lateinit var prefs: QuickyPrefs
    private lateinit var engine: QuickCatchEngine
    private lateinit var overlayController: OverlayController

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastKnownAppPkg: String? = null
    private var pendingHideRunnable: Runnable? = null
    private var manualShowOverride: Boolean = false
    private var accessibilityButtonCallback: AccessibilityButtonController.AccessibilityButtonCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (::overlayController.isInitialized) {
            overlayController.hideDock()
        }
        accessibilityButtonCallback?.let { cb ->
            runCatching { accessibilityButtonController.unregisterAccessibilityButtonCallback(cb) }
        }
        accessibilityButtonCallback = null

        instance = this
        prefs = QuickyPrefs(this)
        engine = QuickCatchEngine(this, prefs)
        overlayController = OverlayController(this, prefs, engine) {
            cancelPendingHide()
            manualShowOverride = false
        }

        registerFloatingAccessibilityButton()

        if (prefs.dockEnabled) {
            syncDockVisibility()
        }
    }

    private fun registerFloatingAccessibilityButton() {
        runCatching {
            val cb = object : AccessibilityButtonController.AccessibilityButtonCallback() {
                override fun onClicked(controller: AccessibilityButtonController?) {
                    mainHandler.post { handleAccessibilityButtonTap() }
                }
            }
            accessibilityButtonCallback = cb
            accessibilityButtonController.registerAccessibilityButtonCallback(cb)
        }
    }

    /**
     * Tapping Android's floating PogoQuicky Accessibility shortcut button toggles
     * the floating dock ON (visible & expanded) or OFF (hidden).
     */
    private fun handleAccessibilityButtonTap() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant 'Display Over Apps' in PogoQuicky first", Toast.LENGTH_SHORT).show()
            return
        }
        cancelPendingHide()
        if (overlayController.isDockVisible()) {
            prefs.dockEnabled = false
            manualShowOverride = false
            overlayController.hideDock()
        } else {
            prefs.dockEnabled = true
            manualShowOverride = true
            overlayController.showAndExpandDock()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        val pkg = event.packageName?.toString()
        if (pkg != null && !isIgnoredOverlayPackage(pkg)) {
            // If user genuinely switched to a different app, clear manual override so auto-hide can work again
            if (pkg != lastKnownAppPkg && !pkg.startsWith(POGO_PACKAGE_PREFIX)) {
                manualShowOverride = false
            }
            lastKnownAppPkg = pkg
        }

        syncDockVisibility()
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        cancelPendingHide()
        accessibilityButtonCallback?.let { cb ->
            runCatching { accessibilityButtonController.unregisterAccessibilityButtonCallback(cb) }
        }
        accessibilityButtonCallback = null
        if (::overlayController.isInitialized) {
            overlayController.hideDock()
        }
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun syncDockVisibility() {
        if (!::overlayController.isInitialized) return
        cancelPendingHide()

        if (!prefs.dockEnabled) {
            manualShowOverride = false
            overlayController.hideDock()
            return
        }
        if (!prefs.onlyInPogo || manualShowOverride) {
            overlayController.showDock()
            return
        }

        when (detectPogoState()) {
            PogoState.IN_POGO -> {
                overlayController.setDockVisibility(true)
            }
            PogoState.DEFINITELY_OTHER_APP -> {
                // Debounce so transient OEM/ARCore/camera-init transitions on first PoGo encounter don't hide the dock
                val hideTask = Runnable {
                    if (prefs.dockEnabled && prefs.onlyInPogo && !manualShowOverride &&
                        detectPogoState() == PogoState.DEFINITELY_OTHER_APP
                    ) {
                        overlayController.setDockVisibility(false)
                    }
                }
                pendingHideRunnable = hideTask
                mainHandler.postDelayed(hideTask, HIDE_DEBOUNCE_MS)
            }
            PogoState.UNKNOWN -> {
                // Main priority: never hide the dock on ambiguous/system-overlay window states
            }
        }
    }

    private enum class PogoState { IN_POGO, DEFINITELY_OTHER_APP, UNKNOWN }

    /**
     * Inspects all interactive TYPE_APPLICATION windows (requires canRetrieveWindowContent=true
     * and flagRetrieveInteractiveWindows). Prioritizes keeping the dock visible whenever Pokémon GO
     * is present or when window info is ambiguous.
     */
    private fun detectPogoState(): PogoState {
        val activeWindows = runCatching { windows }.getOrNull()
        if (!activeWindows.isNullOrEmpty()) {
            var sawActiveOtherApp = false
            var sawActiveUnknownWindow = false
            for (win in activeWindows) {
                if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val title = runCatching { win.title?.toString() }.getOrNull()
                val rootNode = runCatching { win.root }.getOrNull()
                val rootPkg = rootNode?.packageName?.toString()
                runCatching { rootNode?.recycle() }

                if (rootPkg?.startsWith(POGO_PACKAGE_PREFIX) == true ||
                    title?.contains("Pokémon GO", ignoreCase = true) == true ||
                    title?.contains("Pokemon GO", ignoreCase = true) == true
                ) {
                    return PogoState.IN_POGO
                }

                // Only let the currently active/focused app window decide that we left Pokémon GO.
                // Background/inactive windows or Unity windows with temporarily null root (e.g. first encounter camera/AR init)
                // must never hide the dock.
                if (win.isActive || win.isFocused) {
                    if (rootPkg == null) {
                        sawActiveUnknownWindow = true
                    } else if (!isIgnoredOverlayPackage(rootPkg)) {
                        sawActiveOtherApp = true
                    }
                }
            }
            if (sawActiveUnknownWindow) return PogoState.UNKNOWN
            if (sawActiveOtherApp) return PogoState.DEFINITELY_OTHER_APP
        }

        val rootNode = runCatching { rootInActiveWindow }.getOrNull()
        val rootPkg = rootNode?.packageName?.toString()
        runCatching { rootNode?.recycle() }
        if (rootPkg != null && !isIgnoredOverlayPackage(rootPkg)) {
            return if (rootPkg.startsWith(POGO_PACKAGE_PREFIX)) {
                PogoState.IN_POGO
            } else {
                PogoState.DEFINITELY_OTHER_APP
            }
        }

        val fallback = lastKnownAppPkg
        if (fallback != null) {
            return if (fallback.startsWith(POGO_PACKAGE_PREFIX)) {
                PogoState.IN_POGO
            } else {
                PogoState.DEFINITELY_OTHER_APP
            }
        }

        return PogoState.UNKNOWN
    }

    private fun isIgnoredOverlayPackage(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg == "com.android.systemui") return true
        if (pkg == "android") return true
        return IGNORED_PREFIXES.any { pkg.startsWith(it) }
    }

    private fun cancelPendingHide() {
        pendingHideRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingHideRunnable = null
    }

    fun refreshDockPresets() {
        if (::overlayController.isInitialized) {
            overlayController.rebuildPresetButtons()
        }
    }

    fun refreshDockTheme() {
        if (::overlayController.isInitialized) {
            overlayController.refreshDockTheme()
        }
    }

    fun isDockShowing(): Boolean =
        ::overlayController.isInitialized && overlayController.isDockShowing()

    companion object {
        private const val POGO_PACKAGE_PREFIX = "com.nianticlabs.pokemongo"
        private const val HIDE_DEBOUNCE_MS = 900L

        // OEM Game Space / Live Alerts / Input methods / ARCore & permission dialogs
        // that fire transient window events over games (especially on first Pokémon encounter)
        private val IGNORED_PREFIXES = listOf(
            "com.oplus.",
            "com.coloros.",
            "com.oneplus.gamespace",
            "com.oneplus.camera",
            "com.heytap.",
            "com.samsung.android.game.",
            "com.miui.securitycenter",
            "com.google.android.inputmethod",
            "com.android.inputmethod",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.google.android.gms",
            "com.google.ar.core",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller"
        )

        @Volatile
        var instance: QuickCatchAccessibilityService? = null
            private set
    }
}
