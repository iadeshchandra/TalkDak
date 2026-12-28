package app.talkdak.dialer.core

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

/** SIM calling + default-dialer role. Honest scope: TalkDak requests the
 *  DIALER role and places SIM calls via TelecomManager with the chosen
 *  SIM's PhoneAccountHandle. Full InCallService UI lives in telecom/
 *  (TalkDakInCallService + SimCallActivity); device proof still owed.
 *  Emergency numbers always use ACTION_DIAL to the system dialer. */
object SimCaller {

    fun isDefaultDialer(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java)
            return rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        }
        val tm = context.getSystemService(TelecomManager::class.java)
        return tm?.defaultDialerPackage == context.packageName
    }

    fun roleRequestIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java) ?: return null
            if (!rm.isRoleAvailable(RoleManager.ROLE_DIALER) ||
                rm.isRoleHeld(RoleManager.ROLE_DIALER)) return null
            return rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
        }
        return Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
            .putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
                context.packageName)
    }

    /** SIM handles in slot order (SIM1, SIM2). Empty without permission. */
    fun simHandles(context: Context): List<PhoneAccountHandle> = runCatching {
        val tm = context.getSystemService(TelecomManager::class.java)
            ?: return emptyList()
        tm.callCapablePhoneAccounts
    }.getOrDefault(emptyList())

    fun hasCallPhone(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    /** Returns false if permission missing — caller requests it, never fakes. */
    fun callViaSim(context: Context, number: String, simIndex: Int): Boolean {
        if (EmergencyNumbers.isEmergency(number)) return dialEmergency(context, number)
        if (!hasCallPhone(context)) return false
        val uri = Uri.fromParts("tel", number, null)
        val extras = android.os.Bundle()
        simHandles(context).getOrNull(simIndex)?.let {
            extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it)
        }
        val tm = context.getSystemService(TelecomManager::class.java) ?: return false
        return runCatching { tm.placeCall(uri, extras); true }.getOrDefault(false)
    }

    /** Emergency: hand to system dialer prefilled. Never SIP, never auto. */
    fun dialEmergency(context: Context, number: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL,
            Uri.fromParts("tel", number.filter { it.isDigit() }, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
