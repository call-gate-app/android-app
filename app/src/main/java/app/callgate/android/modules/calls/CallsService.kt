package app.callgate.android.modules.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.ActivityCompat
import app.callgate.android.modules.calls.domain.CallDetails
import app.callgate.android.modules.calls.domain.CallState
import app.callgate.android.modules.calls.events.CallEvent
import app.callgate.android.modules.calls.webhooks.CallEventPayload
import app.callgate.android.modules.webhooks.WebHooksService
import app.callgate.android.modules.webhooks.domain.WebHookEvent
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.reflect.Method
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException


class CallsService(
    private val context: Context,
    private val webHooksService: WebHooksService,
) {
    private val telephonyManager: TelephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val telecomManager: TelecomManager =
        context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    fun startCall(phoneNumber: String) {
        val intent = Intent(Intent.ACTION_CALL).apply {
            data = phoneNumber.toUri()
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * Sends a single-shot USSD code and returns the network's reply text.
     * Codes that open an interactive menu are reported by Android as a failure.
     */
    suspend fun sendUssd(code: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            throw UnsupportedOperationException("USSD replies require Android 8.0 or above")
        }
        require(isUssdCode(code)) { "Invalid USSD code format" }
        if (!hasCallPermissions()) {
            throw RuntimeException("Permission not granted")
        }

        return requestUssd(code)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    @SuppressLint("MissingPermission")
    private suspend fun requestUssd(code: String): String =
        suspendCancellableCoroutine { cont ->
            telephonyManager.sendUssdRequest(
                code,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager,
                        request: String,
                        response: CharSequence?
                    ) {
                        if (cont.isActive) {
                            if (response != null) {
                                cont.resume(response.toString())
                            } else {
                                cont.resumeWithException(UssdException(-1))
                            }
                        }
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        if (cont.isActive) cont.resumeWithException(UssdException(failureCode))
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun getCall(): CallDetails {
        if (!hasReadPhoneStatePermissions()) {
            throw RuntimeException("Permission not granted")
        }

        // Get current call state
        return when (val callState = telephonyManager.callState) {
            TelephonyManager.CALL_STATE_IDLE -> CallDetails(null, CallState.Idle)
            TelephonyManager.CALL_STATE_RINGING -> CallDetails(
                telephonyManager.line1Number,
                CallState.Ringing,
            )

            TelephonyManager.CALL_STATE_OFFHOOK -> CallDetails(
                telephonyManager.line1Number,
                CallState.Active,
            )

            else -> throw RuntimeException("Unknown call state $callState")
        }
    }

    @SuppressLint("MissingPermission")
    fun endCall(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return endCallReflection()
        }

        if (!hasAnswerPermissions()) {
            throw RuntimeException("Permission not granted")
        }

        @Suppress("DEPRECATION")
        return telecomManager.endCall()
    }

    fun processEvent(event: CallEvent) {
        val webhookEvent = when (event.type) {
            CallEvent.Type.Ringing -> WebHookEvent.CallRinging
            CallEvent.Type.Started -> WebHookEvent.CallStarted
            CallEvent.Type.Ended -> WebHookEvent.CallEnded
        }

        try {
            webHooksService.emit(
                webhookEvent,
                CallEventPayload(event.phoneNumber)
            )
        } catch (th: Throwable) {
            Log.e("CallsService", "Failed to emit webhook event", th)
        }
    }

    private fun endCallReflection(): Boolean {
        try {
            // Get the getITelephony() method
            val telephonyManagerClass = Class.forName(telephonyManager.javaClass.name)
            val getITelephonyMethod: Method =
                telephonyManagerClass.getDeclaredMethod("getITelephony")
            getITelephonyMethod.isAccessible = true

            // Invoke getITelephony() to get the ITelephony interface
            val telephonyInterface = getITelephonyMethod.invoke(telephonyManager)

            // Get the endCall() method
            val telephonyInterfaceClass = Class.forName(telephonyInterface.javaClass.name)
            val endCallMethod: Method = telephonyInterfaceClass.getDeclaredMethod("endCall")

            // Invoke endCall()
            return endCallMethod.invoke(telephonyInterface) as Boolean
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("Failed to end call", e)
        }
    }

    private fun hasCallPermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasAnswerPermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.ANSWER_PHONE_CALLS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasReadPhoneStatePermissions(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun String.toUri() = Uri.fromParts("tel", this, null)
}

/** Android rejected or failed the USSD request; [failureCode] is a TelephonyManager.USSD_* constant. */
class UssdException(val failureCode: Int) : RuntimeException(
    when (failureCode) {
        TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL -> "USSD service unavailable"
        else -> "USSD request failed"
    }
)

private val ussdCodeRegex = Regex("^[*#][0-9*#]*#$")

fun isUssdCode(code: String) = ussdCodeRegex.matches(code)
