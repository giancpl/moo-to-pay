package it.bitpolito.mootopay.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Native Android BiometricPrompt wrapper (fingerprint / face / device credential)
 * for app unlock, payment authorization, and recovery phrase access.
 */
object BiometricAuth {

    private const val PREFS_NAME = "moo_security_prefs"
    private const val KEY_APP_LOCK = "biometric_app_lock"
    private const val KEY_PAY_AUTH = "biometric_pay_auth"

    private val _appLockEnabled = MutableStateFlow(true)
    val appLockEnabled = _appLockEnabled.asStateFlow()

    private val _payAuthEnabled = MutableStateFlow(true)
    val payAuthEnabled = _payAuthEnabled.asStateFlow()

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _appLockEnabled.value = prefs.getBoolean(KEY_APP_LOCK, true)
        _payAuthEnabled.value = prefs.getBoolean(KEY_PAY_AUTH, true)
        initialized = true
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_APP_LOCK, enabled)
            .apply()
        _appLockEnabled.value = enabled
    }

    fun setPayAuthEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PAY_AUTH, enabled)
            .apply()
        _payAuthEnabled.value = enabled
    }

    private fun allowedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(allowedAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onCancelOrError: (String?) -> Unit = {},
    ) {
        if (!canAuthenticate(activity)) {
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val userCanceled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onCancelOrError(if (userCanceled) null else errString.toString())
                }

                override fun onAuthenticationFailed() {
                    // System UI already prompts user to try again.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(allowedAuthenticators())
            .build()

        prompt.authenticate(promptInfo)
    }
}
