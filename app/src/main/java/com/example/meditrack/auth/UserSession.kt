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
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

enum class AuthProvider {
    GOOGLE,
    EMAIL,
}

/** Verified user identity persisted locally so the app keeps working offline after sign-in. */
data class SignedInUser(
    val email: String,
    val displayName: String,
    val provider: AuthProvider = AuthProvider.GOOGLE,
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

private val EMAIL_REGEX = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")
const val MIN_PASSWORD_LENGTH = 6

fun isValidEmailFormat(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

data class StoredLocalAccount(
    val email: String,
    val displayName: String,
    val salt: String,
    val passwordHash: String,
)

interface LocalAccountStore {
    fun find(email: String): StoredLocalAccount?
    fun save(account: StoredLocalAccount)
}

class SharedPrefsLocalAccountStore(private val prefs: SharedPreferences) : LocalAccountStore {
    override fun find(email: String): StoredLocalAccount? {
        val key = email.trim().lowercase(Locale.ROOT)
        val raw = prefs.getString(key, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            StoredLocalAccount(
                email = json.getString("email"),
                displayName = json.getString("displayName"),
                salt = json.getString("salt"),
                passwordHash = json.getString("passwordHash"),
            )
        }.getOrNull()
    }

    override fun save(account: StoredLocalAccount) {
        val key = account.email.trim().lowercase(Locale.ROOT)
        val json = JSONObject().apply {
            put("email", account.email.trim())
            put("displayName", account.displayName.trim())
            put("salt", account.salt)
            put("passwordHash", account.passwordHash)
        }
        prefs.edit().putString(key, json.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "meditrack_local_accounts"

        fun create(context: Context): SharedPrefsLocalAccountStore =
            SharedPrefsLocalAccountStore(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}

sealed interface LocalAuthOutcome {
    data class Success(val user: SignedInUser) : LocalAuthOutcome
    data object InvalidEmail : LocalAuthOutcome
    data object PasswordTooShort : LocalAuthOutcome
    data object EmailAlreadyRegistered : LocalAuthOutcome
    data object AccountNotFound : LocalAuthOutcome
    data object WrongPassword : LocalAuthOutcome
}

object PasswordHasher {
    private val random = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hash(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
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
        val providerName = prefs.getString(KEY_PROVIDER, AuthProvider.GOOGLE.name).orEmpty()
        val provider = runCatching { AuthProvider.valueOf(providerName) }.getOrDefault(AuthProvider.GOOGLE)
        val signedInAt = prefs.getLong(KEY_SIGNED_IN_AT, 0L)
        return SignedInUser(email = email, displayName = name, provider = provider, signedInAtMillis = signedInAt)
    }

    override fun save(user: SignedInUser) {
        prefs.edit()
            .putString(KEY_EMAIL, user.email.trim())
            .putString(KEY_NAME, user.displayName.trim().ifEmpty { displayNameFromEmail(user.email) })
            .putString(KEY_PROVIDER, user.provider.name)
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
        private const val KEY_PROVIDER = "provider"
        private const val KEY_SIGNED_IN_AT = "signed_in_at"

        fun create(context: Context): SharedPrefsAuthSessionStore =
            SharedPrefsAuthSessionStore(context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }
}

/** Holds reactive sign-in state across the app and handles both Google and local Email accounts. */
class UserSessionManager(
    private val store: AuthSessionStore,
    private val accounts: LocalAccountStore = InMemoryLocalAccountStore(),
) {
    private val _user = MutableStateFlow(store.load())
    val user: StateFlow<SignedInUser?> = _user.asStateFlow()

    fun signIn(
        email: String,
        displayName: String? = null,
        provider: AuthProvider = AuthProvider.GOOGLE,
        nowMillis: Long = System.currentTimeMillis(),
    ): SignedInUser {
        val cleanEmail = email.trim()
        require(cleanEmail.isNotEmpty()) { "Email must not be blank" }
        val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: displayNameFromEmail(cleanEmail)
        val signedIn = SignedInUser(
            email = cleanEmail,
            displayName = cleanName,
            provider = provider,
            signedInAtMillis = nowMillis,
        )
        store.save(signedIn)
        _user.value = signedIn
        return signedIn
    }

    fun registerWithEmail(
        email: String,
        password: String,
        displayName: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): LocalAuthOutcome {
        val cleanEmail = email.trim()
        if (!isValidEmailFormat(cleanEmail)) return LocalAuthOutcome.InvalidEmail
        if (password.length < MIN_PASSWORD_LENGTH) return LocalAuthOutcome.PasswordTooShort
        if (accounts.find(cleanEmail) != null) return LocalAuthOutcome.EmailAlreadyRegistered

        val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: displayNameFromEmail(cleanEmail)
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hash(salt, password)
        accounts.save(StoredLocalAccount(cleanEmail, cleanName, salt, hash))
        return LocalAuthOutcome.Success(
            signIn(cleanEmail, cleanName, provider = AuthProvider.EMAIL, nowMillis = nowMillis),
        )
    }

    fun signInWithEmail(
        email: String,
        password: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): LocalAuthOutcome {
        val cleanEmail = email.trim()
        if (!isValidEmailFormat(cleanEmail)) return LocalAuthOutcome.InvalidEmail
        val stored = accounts.find(cleanEmail) ?: return LocalAuthOutcome.AccountNotFound
        if (PasswordHasher.hash(stored.salt, password) != stored.passwordHash) {
            return LocalAuthOutcome.WrongPassword
        }
        return LocalAuthOutcome.Success(
            signIn(stored.email, stored.displayName, provider = AuthProvider.EMAIL, nowMillis = nowMillis),
        )
    }

    fun signOut() {
        store.clear()
        _user.value = null
    }

    companion object {
        @Volatile private var instance: UserSessionManager? = null

        fun get(context: Context): UserSessionManager = instance ?: synchronized(this) {
            instance ?: UserSessionManager(
                store = SharedPrefsAuthSessionStore.create(context),
                accounts = SharedPrefsLocalAccountStore.create(context),
            ).also { instance = it }
        }
    }
}

internal class InMemoryLocalAccountStore : LocalAccountStore {
    private val map = mutableMapOf<String, StoredLocalAccount>()
    override fun find(email: String): StoredLocalAccount? = map[email.trim().lowercase(Locale.ROOT)]
    override fun save(account: StoredLocalAccount) {
        map[account.email.trim().lowercase(Locale.ROOT)] = account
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
            // Safe to ignore when signed in via device account picker or local email.
        }
    }
}
