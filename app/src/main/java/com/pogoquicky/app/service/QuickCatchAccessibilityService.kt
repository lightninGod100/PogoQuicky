package com.pogoquicky.app.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs = QuickyPrefs(this)
        engine = QuickCatchEngine(this, prefs)
        overlayController = OverlayController(this, prefs, engine)

        if (prefs.dockEnabled) {
            syncDockVisibility()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Ignore our own overlay, SystemUI, keyboards, and OEM Game Space / Live Alert banners
        if (isIgnoredOverlayPackage(pkg)) return

        lastKnownAppPkg = pkg
        syncDockVisibility()
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        cancelPendingHide()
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
            overlayController.hideDock()
            return
        }
        if (!prefs.onlyInPogo) {
            overlayController.showDock()
            return
        }

        if (isPogoCurrentlyVisible()) {
            overlayController.setDockVisibility(true)
        } else {
            // Brief debounce so transient OEM popups/game-toolkit banners don't hide the dock mid-catch
            val hideTask = Runnable {
                if (prefs.dockEnabled && prefs.onlyInPogo && !isPogoCurrentlyVisible()) {
                    overlayController.setDockVisibility(false)
                }
            }
            pendingHideRunnable = hideTask
            mainHandler.postDelayed(hideTask, 350L)
        }
    }

    /**
     * Checks all interactive application windows first (immune to OEM Game Space, Live Alerts,
     * volume popups, and notification shade), falling back to rootInActiveWindow and lastKnownAppPkg.
     */
    private fun isPogoCurrentlyVisible(): Boolean {
        val activeWindows = runCatching { windows }.getOrNull()
        if (!activeWindows.isNullOrEmpty()) {
            val hasPogoAppWindow = activeWindows.any { win ->
                if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) return@any false
                val rootPkg = runCatching { win.root?.packageName?.toString() }.getOrNull()
                rootPkg?.startsWith(POGO_PACKAGE_PREFIX) == true
            }
            if (hasPogoAppWindow) return true

            // If another real TYPE_APPLICATION window is visible and PoGo is not among them, PoGo is not foreground
            val hasOtherAppWindow = activeWindows.any { win ->
                if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) return@any false
                val rootPkg = runCatching { win.root?.packageName?.toString() }.getOrNull()
                rootPkg != null && !isIgnoredOverlayPackage(rootPkg)
            }
            if (hasOtherAppWindow) return false
        }

        val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        if (rootPkg != null && !isIgnoredOverlayPackage(rootPkg)) {
            return rootPkg.startsWith(POGO_PACKAGE_PREFIX)
        }

        return lastKnownAppPkg?.startsWith(POGO_PACKAGE_PREFIX) == true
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

    fun isDockShowing(): Boolean =
        ::overlayController.isInitialized && overlayController.isDockShowing()

    companion object {
        private const val POGO_PACKAGE_PREFIX = "com.nianticlabs.pokemongo"

        // OEM Game Space / Live Alerts / Input methods that fire transient window events over games
        private val IGNORED_PREFIXES = listOf(
            "com.oplus.games",
            "com.coloros.gamespace",
            "com.oneplus.gamespace",
            "com.oplus.exsystemservice",
            "com.oplus.notificationmanager",
            "com.samsung.android.game.",
            "com.miui.securitycenter",
            "com.google.android.inputmethod",
            "com.android.inputmethod"
        )

        @Volatile
        var instance: QuickCatchAccessibilityService? = null
            private set
    }
}
