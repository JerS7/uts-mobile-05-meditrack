package com.example.meditrack.auth

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.meditrack.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** Verified Google identity persisted locally so the app keeps working offline after sign-in. */
data class SignedInUser(
    val email: String,
    val displayName: String,
    val signedInAtMillis: Long = System.currentTimeMillis(),
) {
    val initial: String
        get() = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: email.trim().firstOrNull()?.uppercaseChar()?.toString()
            ?: "M"
}

/** Derives a readable name from an email local-part when no display name is provided. */
fun displayNameFromEmail(email: String): String {
    val local = email.substringBefore('@').trim()
    if (local.isEmpty()) return email.trim()
    val words = local.split('.', '_', '-', '+')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (words.isEmpty()) return local
    return words.joinToString(" ") { word ->
        word.lowercase(Locale.ROOT).replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }
}

interface AuthSessionStore {
    fun load(): SignedInUser?
    fun save(user: SignedInUser)
    fun clear()
}

class SharedPrefsAuthSessionStore(private val prefs: SharedPreferences) : AuthSessionStore {
    override fun load(): SignedInUser? {
        val email = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: displayNameFromEmail(email)
        val signedInAt = prefs.getLong(KEY_SIGNED_IN_AT, 0L)
        return SignedInUser(email = email, displayName = name, signedInAtMillis = signedInAt)
    }

    override fun save(user: SignedInUser) {
        prefs.edit()
            .putString(KEY_EMAIL, user.email.trim())
            .putString(KEY_NAME, user.displayName.trim().ifEmpty { displayNameFromEmail(user.email) })
            .putLong(KEY_SIGNED_IN_AT, user.signedInAtMillis)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "meditrack_auth_session"
        private const val KEY_EMAIL = "email"
        private const val KEY_NAME = "display_name"
        private const val KEY_SIGNED_IN_AT = "signed_in_at"

        fun create(context: Context): SharedPrefsAuthSessionStore =
            SharedPrefsAuthSessionStore(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}

/** Holds reactive sign-in state across the app and persists it locally for offline launches. */
class UserSessionManager(private val store: AuthSessionStore) {
    private val _user = MutableStateFlow(store.load())
    val user: StateFlow<SignedInUser?> = _user.asStateFlow()

    fun signIn(email: String, displayName: String? = null, nowMillis: Long = System.currentTimeMillis()): SignedInUser {
        val cleanEmail = email.trim()
        require(cleanEmail.isNotEmpty()) { "Email must not be blank" }
        val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: displayNameFromEmail(cleanEmail)
        val signedIn = SignedInUser(email = cleanEmail, displayName = cleanName, signedInAtMillis = nowMillis)
        store.save(signedIn)
        _user.value = signedIn
        return signedIn
    }

    fun signOut() {
        store.clear()
        _user.value = null
    }

    companion object {
        @Volatile private var instance: UserSessionManager? = null

        fun get(context: Context): UserSessionManager = instance ?: synchronized(this) {
            instance ?: UserSessionManager(SharedPrefsAuthSessionStore.create(context)).also { instance = it }
        }
    }
}

sealed interface GoogleAuthOutcome {
    data class Success(val email: String, val displayName: String?) : GoogleAuthOutcome
    data object Cancelled : GoogleAuthOutcome
    /** Indicates OAuth Web Client ID is not configured or mismatched; use system Google Account picker. */
    data object UseSystemAccountPicker : GoogleAuthOutcome
}

object GoogleSignInHelper {
    private const val GOOGLE_ACCOUNT_TYPE = "com.google"

    /**
     * Attempts Credential Manager sign-in when `google_web_client_id` is configured.
     * Falls back to Android's native Google Account picker when no OAuth Web Client ID is set.
     */
    suspend fun signInWithCredentialManager(activity: Activity): GoogleAuthOutcome {
        val webClientId = activity.getString(R.string.google_web_client_id).trim()
        if (webClientId.isEmpty()) return GoogleAuthOutcome.UseSystemAccountPicker
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleAuthOutcome.Success(email = token.id, displayName = token.displayName)
            } else {
                GoogleAuthOutcome.UseSystemAccountPicker
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthOutcome.Cancelled
        } catch (_: Exception) {
            GoogleAuthOutcome.UseSystemAccountPicker
        }
    }

    /** Official Android system dialog that lets the user choose or add a real Google account on the device. */
    fun createGoogleAccountPickerIntent(): Intent = AccountManager.newChooseAccountIntent(
        null,
        null,
        arrayOf(GOOGLE_ACCOUNT_TYPE),
        null,
        null,
        null,
        null,
    )

    fun parseAccountPickerResult(resultCode: Int, data: Intent?): GoogleAuthOutcome {
        if (resultCode != Activity.RESULT_OK || data == null) return GoogleAuthOutcome.Cancelled
        val accountName = data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim().orEmpty()
        val accountType = data.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)?.trim().orEmpty()
        if (accountName.isEmpty() || (accountType.isNotEmpty() && accountType != GOOGLE_ACCOUNT_TYPE)) {
            return GoogleAuthOutcome.Cancelled
        }
        return GoogleAuthOutcome.Success(email = accountName, displayName = displayNameFromEmail(accountName))
    }

    suspend fun clearCredentialState(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Safe to ignore when signed in via device account picker or offline.
        }
    }
}
