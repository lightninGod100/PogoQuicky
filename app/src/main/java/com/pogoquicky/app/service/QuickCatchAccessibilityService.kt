package com.pogoquicky.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.pogoquicky.app.data.QuickyPrefs
import com.pogoquicky.app.gesture.QuickCatchEngine
import com.pogoquicky.app.overlay.OverlayController

class QuickCatchAccessibilityService : AccessibilityService() {

    private lateinit var prefs: QuickyPrefs
    private lateinit var engine: QuickCatchEngine
    private lateinit var overlayController: OverlayController

    private var currentForegroundPkg: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs = QuickyPrefs(this)
        engine = QuickCatchEngine(this, prefs)
        overlayController = OverlayController(this, prefs, engine)

        if (prefs.dockEnabled && !prefs.onlyInPogo) {
            overlayController.showDock()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Ignore our own overlay and SystemUI so notifications/dock taps don't cause flicker
        if (pkg == packageName || pkg == "com.android.systemui") return

        currentForegroundPkg = pkg
        syncDockVisibility()
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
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
        if (!prefs.dockEnabled) {
            overlayController.hideDock()
            return
        }
        if (!prefs.onlyInPogo) {
            overlayController.showDock()
            return
        }
        val inPogo = currentForegroundPkg?.startsWith(POGO_PACKAGE_PREFIX) == true
        overlayController.setDockVisibility(inPogo)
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

        @Volatile
        var instance: QuickCatchAccessibilityService? = null
            private set
    }
}
