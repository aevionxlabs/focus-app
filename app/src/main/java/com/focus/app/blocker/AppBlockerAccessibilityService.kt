package com.focus.app.blocker

import android.accessibilityservice.AccessibilityService
import android.app.AppOpsManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.focus.app.FocusApplication
import com.focus.app.focus.FocusStateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AppBlockerAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private var userBlockedPackages = mutableSetOf<String>()
    private var job: Job? = null
    private var lastInterceptTime = 0L
    private var lastInterceptPackage: String? = null
    private var lastShortsCheckTime = 0L

    companion object {
        // Known short-form video & reels package identifiers
        val SHORT_FORM_PACKAGES = setOf(
            "com.zhiliaoapp.musically",       // TikTok
            "com.zhiliaoapp.musically.go",    // TikTok Lite
            "com.ss.android.ugc.trill",       // TikTok Asian
            "com.instagram.android",          // Instagram (Reels)
            "com.instagram.lite",             // Instagram Lite
            "com.facebook.katana",            // Facebook
            "com.facebook.lite",              // Facebook Lite
            "com.snapchat.android",           // Snapchat (Spotlight)
            "in.mohalla.sharechat",           // ShareChat
            "video.like",                     // Likee
            "com.kwai.video"                  // Kwai
        )

        const val YOUTUBE_PACKAGE = "com.google.android.youtube"

        private val PROTECTED_SYSTEM_PACKAGES = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.miui.securitycenter",
            "com.coloros.safecenter",
            "com.oplus.appdetail"
        )

        private val TAMPER_KEYWORDS = listOf(
            "uninstall",
            "force stop",
            "deactivate",
            "device admin",
            "accessibility",
            "use focus",
            "clear data",
            "clear storage"
        )

        // Helper to check whether PiP is allowed for a package
        fun isPipAllowedForPackage(context: Context, packageName: String): Boolean {
            return try {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
                val uid = context.packageManager.getApplicationInfo(packageName, 0).uid
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_PICTURE_IN_PICTURE, uid, packageName)
                    mode == AppOpsManager.MODE_ALLOWED
                } else {
                    false
                }
            } catch (e: Exception) {
                false
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Initialize synchronously from fast cache
        userBlockedPackages.addAll(FocusStateManager.getCachedBlockedPackages())

        job = serviceScope.launch {
            FocusApplication.repository.blockedPackages.collect { pkgs ->
                userBlockedPackages.clear()
                userBlockedPackages.addAll(pkgs)
                FocusStateManager.syncBlockedPackages(pkgs)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!FocusStateManager.isFocusActive()) return

        // 0. If overlay popup is currently displayed, skip processing to avoid heavy lag & loop
        if (BlockOverlayActivity.isShowing) return

        // Ignore rapid scroll and high-frequency non-window events that cause device freezing
        val eventType = event.eventType
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            return
        }

        if (userBlockedPackages.isEmpty()) {
            userBlockedPackages.addAll(FocusStateManager.getCachedBlockedPackages())
        }

        val eventPkg = event.packageName?.toString()
        val now = SystemClock.uptimeMillis()

        // Per-package throttle: ignore same-package duplicate events within 500ms
        if (eventPkg == lastInterceptPackage && (now - lastInterceptTime < 500)) {
            return
        }

        // 1. Direct window state inspection from current event
        if (eventPkg != null && eventPkg != applicationContext.packageName) {
            if (userBlockedPackages.contains(eventPkg) || SHORT_FORM_PACKAGES.contains(eventPkg)) {
                triggerBlock(eventPkg, "Restricted App")
                return
            }

            // Ultra Focus strict tamper & uninstall protection
            if (FocusStateManager.isUltraFocus() &&
                (PROTECTED_SYSTEM_PACKAGES.contains(eventPkg) || eventPkg.contains("packageinstaller"))
            ) {
                val root = rootInActiveWindow
                val isInstaller = eventPkg.contains("packageinstaller")
                if (isUninstallOrTamperScreen(root, event, isInstaller)) {
                    lastInterceptTime = SystemClock.uptimeMillis()
                    lastInterceptPackage = eventPkg
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    triggerBlock(eventPkg, "Uninstall Protected • Ultra Focus")
                    return
                }
            }
        }

        // 2. Picture-in-Picture (PiP) & Floating Window Scan across ALL interactive windows
        // When YouTube or video apps enter PiP, the foreground activity becomes the launcher/home,
        // but the PiP window is present in getWindows()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val windowList = windows
                for (window in windowList) {
                    val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        window.isInPictureInPictureMode
                    } else {
                        window.type == AccessibilityWindowInfo.TYPE_APPLICATION && !window.isFocused
                    }
                    val rootNode = window.root
                    val winPkg = rootNode?.packageName?.toString() ?: window.title?.toString()
                    if (winPkg != null && winPkg != applicationContext.packageName) {
                        if (userBlockedPackages.contains(winPkg) || winPkg == YOUTUBE_PACKAGE || SHORT_FORM_PACKAGES.contains(winPkg)) {
                            if (isPip || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && window.isInPictureInPictureMode)) {
                                // Try closing the PiP window if it exposes a close action
                                try {
                                    val closeNodes = rootNode?.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/close")
                                    closeNodes?.firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                                } catch (_: Exception) {}

                                lastInterceptTime = SystemClock.uptimeMillis()
                                lastInterceptPackage = winPkg
                                pauseMediaPlayback()
                                performGlobalAction(GLOBAL_ACTION_BACK)
                                BlockOverlayActivity.show(
                                    applicationContext,
                                    winPkg,
                                    "Picture-in-Picture Restricted",
                                    isSmallPopup = true
                                )
                                return
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Ignore window enumeration errors if platform restricts
            }
        }

        // 3. In-app YouTube Shorts Player Detection (Throttled to max once every 1200ms to eliminate UI stutter)
        if (eventPkg == YOUTUBE_PACKAGE && (now - lastShortsCheckTime >= 1200L)) {
            lastShortsCheckTime = now
            val root = rootInActiveWindow
            if (root != null && isShortsActive(root)) {
                lastInterceptTime = SystemClock.uptimeMillis()
                lastInterceptPackage = eventPkg
                pauseMediaPlayback()
                performGlobalAction(GLOBAL_ACTION_BACK)
                BlockOverlayActivity.show(
                    applicationContext,
                    eventPkg,
                    "YouTube Shorts Restricted",
                    isSmallPopup = true
                )
                return
            }
        }
    }

    private fun isShortsActive(root: AccessibilityNodeInfo): Boolean {
        return try {
            val shortsNodes = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/reel_player_page_view")
            if (shortsNodes.isNotEmpty()) return true

            val reelNodes = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/reel_recycler")
            if (reelNodes.isNotEmpty()) return true

            val bottomBarShorts = root.findAccessibilityNodeInfosByText("Shorts")
            for (node in bottomBarShorts) {
                if (node.isSelected || node.isChecked) {
                    return true
                }
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun isUninstallOrTamperScreen(
        root: AccessibilityNodeInfo?,
        event: AccessibilityEvent,
        isInstaller: Boolean
    ): Boolean {
        return try {
            var mentionsFocus = false
            var mentionsTamper = isInstaller

            val eventText = event.text.joinToString(" ")
            if (eventText.contains("FOCUS") || eventText.contains(applicationContext.packageName, ignoreCase = true)) {
                mentionsFocus = true
            }
            if (!mentionsTamper && TAMPER_KEYWORDS.any { eventText.contains(it, ignoreCase = true) }) {
                mentionsTamper = true
            }

            if (root != null) {
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(root)
                var visited = 0
                while (queue.isNotEmpty() && visited < 120) {
                    val node = queue.removeFirst()
                    visited++
                    val text = node.text?.toString().orEmpty()
                    val desc = node.contentDescription?.toString().orEmpty()
                    if (text.contains("FOCUS") || desc.contains("FOCUS") ||
                        text.contains(applicationContext.packageName, ignoreCase = true)
                    ) {
                        mentionsFocus = true
                    }
                    if (!mentionsTamper &&
                        (TAMPER_KEYWORDS.any { text.contains(it, ignoreCase = true) } ||
                            TAMPER_KEYWORDS.any { desc.contains(it, ignoreCase = true) })
                    ) {
                        mentionsTamper = true
                    }
                    if (mentionsFocus && mentionsTamper) return true

                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let { queue.add(it) }
                    }
                }
            }
            mentionsFocus && mentionsTamper
        } catch (_: Exception) {
            false
        }
    }

    private fun pauseMediaPlayback() {
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE))
            audioManager?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE))
        } catch (_: Exception) {}
    }

    private fun triggerBlock(packageName: String, reason: String) {
        lastInterceptTime = SystemClock.uptimeMillis()
        lastInterceptPackage = packageName
        // 1. Instantly force return to home to collapse the restricted app
        performGlobalAction(GLOBAL_ACTION_HOME)
        // 2. Display the restriction overlay
        BlockOverlayActivity.show(applicationContext, packageName, reason)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }
}
