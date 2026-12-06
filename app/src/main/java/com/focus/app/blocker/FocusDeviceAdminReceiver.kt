package com.focus.app.blocker

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.focus.app.focus.FocusStateManager

/**
 * Prevents FOCUS from being uninstalled at the OS level while Device Admin is active,
 * especially during Ultra Focus sessions.
 */
class FocusDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return if (FocusStateManager.isUltraFocus()) {
            "Ultra Focus Mode is active. App uninstall and deactivation are locked until your session ends."
        } else {
            "Disabling Device Admin allows FOCUS to be uninstalled."
        }
    }

    companion object {
        fun getComponentName(context: Context): ComponentName =
            ComponentName(context, FocusDeviceAdminReceiver::class.java)

        fun isAdminActive(context: Context): Boolean {
            return try {
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                    ?: return false
                dpm.isAdminActive(getComponentName(context))
            } catch (_: Exception) {
                false
            }
        }

        fun requestActivation(context: Context) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, getComponentName(context))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Prevents uninstalling FOCUS while Ultra Focus mode is active."
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
