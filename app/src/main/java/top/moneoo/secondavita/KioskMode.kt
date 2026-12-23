package top.moneoo.secondavita

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context

object KioskMode {

    private const val PREFS_NAME = "kiosk_mode"
    private const val KEY_BLOCK_STATUS_BAR = "block_status_bar"

    private fun devicePolicyManager(context: Context) =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private fun adminComponent(context: Context) =
        ComponentName(context, KioskAdminReceiver::class.java)

    fun isDeviceOwner(context: Context): Boolean {
        val manager = devicePolicyManager(context)
        return manager.isDeviceOwnerApp(context.packageName) &&
            manager.isAdminActive(adminComponent(context))
    }

    fun isStatusBarBlocked(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BLOCK_STATUS_BAR, true)

    fun applyStatusBarPolicy(context: Context) {
        if (!isDeviceOwner(context)) return
        devicePolicyManager(context).setStatusBarDisabled(
            adminComponent(context),
            isStatusBarBlocked(context)
        )
    }

    fun setStatusBarBlocked(context: Context, blocked: Boolean): Boolean {
        if (!isDeviceOwner(context)) return false
        devicePolicyManager(context).setStatusBarDisabled(adminComponent(context), blocked)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BLOCK_STATUS_BAR, blocked)
            .apply()
        return true
    }

    fun temporarilyAllowStatusBar(context: Context) {
        if (isDeviceOwner(context)) {
            devicePolicyManager(context).setStatusBarDisabled(adminComponent(context), false)
        }
    }
}
