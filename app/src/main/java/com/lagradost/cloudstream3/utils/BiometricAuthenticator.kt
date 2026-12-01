package com.lagradost.cloudstream3.utils

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.getString
import androidx.fragment.app.FragmentActivity
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.R

object BiometricAuthenticator {

    const val TAG = "cs3Auth"
    private const val MAX_FAILED_ATTEMPTS = 3
    private var failedAttempts = 0
    private var biometricManager: BiometricManager? = null
    var biometricPrompt: BiometricPrompt? = null
    var promptInfo: BiometricPrompt.PromptInfo? = null
    private var authCallbackRef: java.lang.ref.WeakReference<BiometricCallback>? = null
    var authCallback: BiometricCallback? // listen to authentication success
        get() = authCallbackRef?.get()
        set(value) {
            authCallbackRef = value?.let { java.lang.ref.WeakReference(it) }
        }

    private fun initializeBiometrics(activity: FragmentActivity) {
        val executor = ContextCompat.getMainExecutor(activity)
        val actRef = java.lang.ref.WeakReference(activity)

        biometricManager = BiometricManager.from(activity.applicationContext)

        biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    showToast("$errString")
                    Log.e(TAG, "$errorCode")
                    val cb = authCallback
                    clear()
                    cb?.onAuthenticationError()
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    failedAttempts = 0
                    val cb = authCallback
                    clear()
                    cb?.onAuthenticationSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    failedAttempts++
                    if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                        failedAttempts = 0
                        val cb = authCallback
                        clear()
                        cb?.onAuthenticationError()
                        actRef.get()?.finish()
                    }
                }
            })
    }

    fun clear(owner: BiometricCallback? = null) {
        if (owner != null && authCallback !== owner) return
        try {
            biometricPrompt?.cancelAuthentication()
        } catch (_: Exception) {}
        failedAttempts = 0
        biometricPrompt = null
        promptInfo = null
        authCallback = null
        biometricManager = null
    }

    @Suppress("DEPRECATION")
    // authentication dialog prompt builder
    private fun authenticationDialog(
        activity: Activity,
        title: Int,
        setDeviceCred: Boolean,
    ) {
        val description = activity.getString(R.string.biometric_prompt_description)
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(title))
            .setDescription(description)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authFlag = if (setDeviceCred) {
                DEVICE_CREDENTIAL or BIOMETRIC_WEAK or BIOMETRIC_STRONG
            } else {
                BIOMETRIC_WEAK or BIOMETRIC_STRONG
            }
            builder.setAllowedAuthenticators(authFlag)
            if (!setDeviceCred) {
                builder.setNegativeButtonText(activity.getString(android.R.string.cancel))
            }
        } else {
            if (setDeviceCred) {
                builder.setDeviceCredentialAllowed(true)
            } else {
                builder.setNegativeButtonText(activity.getString(android.R.string.cancel))
            }
        }
        promptInfo = builder.build()
    }

    private fun isBiometricHardWareAvailable(): Boolean {
        // Authentication occurs only when this is true and device is truly capable.
        var result = false
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> {
                @SuppressLint("RestrictedApi")
                when (biometricManager?.canAuthenticate(
                    DEVICE_CREDENTIAL or BIOMETRIC_STRONG or BIOMETRIC_WEAK
                )) {
                    BiometricManager.BIOMETRIC_SUCCESS -> result = true
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_IDENTITY_CHECK_NOT_ACTIVE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> result = false
                    BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> result = false
                    else -> result = false
                }
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                @Suppress("SwitchIntDef")
                when (biometricManager?.canAuthenticate(
                    DEVICE_CREDENTIAL or BIOMETRIC_STRONG or BIOMETRIC_WEAK
                )) {
                    BiometricManager.BIOMETRIC_SUCCESS -> result = true
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> result = false
                    BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> result = false
                }
            }

            else -> {
                @Suppress("DEPRECATION", "SwitchIntDef")
                when (biometricManager?.canAuthenticate()) {
                    BiometricManager.BIOMETRIC_SUCCESS -> result = true
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> result = false
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> result = false
                    BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> result = false
                    BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> result = false
                }
            }
        }

        return result
    }

    // checks if device is secured i.e has at least some type of lock
    fun deviceHasPasswordPinLock(context: Context?): Boolean {
        val keyMgr =
            context?.getSystemService(AppCompatActivity.KEYGUARD_SERVICE) as? KeyguardManager
        return keyMgr?.isKeyguardSecure ?: false
    }

    // function to start authentication in any fragment or activity
    fun startBiometricAuthentication(
        activity: FragmentActivity,
        title: Int,
        setDeviceCred: Boolean,
        callback: BiometricCallback? = activity as? BiometricCallback
    ) {
        clear()
        initializeBiometrics(activity)
        authCallback = callback
        if (isBiometricHardWareAvailable()) {
            authenticationDialog(activity, title, setDeviceCred)
            promptInfo?.let { biometricPrompt?.authenticate(it) }
        } else {
            if (deviceHasPasswordPinLock(activity)) {
                authenticationDialog(activity, R.string.password_pin_authentication_title, true)
                promptInfo?.let { biometricPrompt?.authenticate(it) }
            } else {
                val cb = authCallback
                showToast(R.string.biometric_unsupported)
                clear()
                cb?.onAuthenticationError()
            }
        }
    }

    fun isAuthEnabled(ctx: Context):Boolean {
        return ctx.let {
            PreferenceManager.getDefaultSharedPreferences(ctx)
                .getBoolean(getString(ctx, R.string.biometric_key), false)
        }
    }

    interface BiometricCallback {
        fun onAuthenticationSuccess()
        fun onAuthenticationError()
    }
}
