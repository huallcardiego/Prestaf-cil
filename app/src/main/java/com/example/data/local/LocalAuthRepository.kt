package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "credigestor_auth_session")

data class LocalSession(
    val username: String,
    val displayName: String
)

class LocalAuthRepository(
    private val context: Context,
    private val accountDao: ManagerAccountDao
) {
    constructor(context: Context) : this(
        context.applicationContext,
        AppDatabase.getInstance(context.applicationContext).managerAccountDao()
    )

    private object Keys {
        val ACTIVE_USERNAME = stringPreferencesKey("active_username")
        val ACTIVE_DISPLAY_NAME = stringPreferencesKey("active_display_name")
    }

    val activeSessionFlow: Flow<LocalSession?> = context.authDataStore.data.map { prefs ->
        val username = prefs[Keys.ACTIVE_USERNAME]
        val displayName = prefs[Keys.ACTIVE_DISPLAY_NAME]
        if (username.isNullOrBlank()) null else LocalSession(username, displayName ?: username)
    }

    val accountCountFlow: Flow<Int> = accountDao.observeAccountCount()

    suspend fun getActiveSessionSnapshot(): LocalSession? = activeSessionFlow.first()

    suspend fun registerManager(
        rawUsername: String,
        rawDisplayName: String,
        password: String
    ): Result<LocalSession> = withContext(Dispatchers.Default) {
        val username = rawUsername.trim().lowercase()
        val displayName = rawDisplayName.trim().ifBlank { rawUsername.trim() }
        if (username.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("El usuario debe tener al menos 3 caracteres."))
        }
        if (!username.matches(Regex("^[a-z0-9._-]+$"))) {
            return@withContext Result.failure(IllegalArgumentException("Usa solo letras, números, puntos o guiones en el usuario."))
        }
        if (password.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("La clave debe tener al menos 4 caracteres."))
        }

        val existing = accountDao.findByUsername(username)
        if (existing != null) {
            return@withContext Result.failure(IllegalStateException("Ese usuario ya existe. Inicia sesión con tu clave."))
        }

        val salt = PasswordHasher.generateSaltBase64()
        val passwordChars = password.toCharArray()
        val hash = try {
            PasswordHasher.hashPasswordBase64(passwordChars, salt)
        } finally {
            passwordChars.fill('\u0000')
        }

        accountDao.insertAccount(
            ManagerAccountEntity(
                username = username,
                displayName = displayName,
                passwordHashBase64 = hash,
                saltBase64 = salt,
                createdAtMillis = System.currentTimeMillis()
            )
        )

        val session = LocalSession(username = username, displayName = displayName)
        saveSession(session)
        Result.success(session)
    }

    suspend fun login(rawUsername: String, password: String): Result<LocalSession> = withContext(Dispatchers.Default) {
        val username = rawUsername.trim().lowercase()
        if (username.isBlank() || password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Ingresa tu usuario y clave."))
        }
        val account = accountDao.findByUsername(username)
            ?: return@withContext Result.failure(IllegalArgumentException("Usuario o clave incorrectos."))

        val passwordChars = password.toCharArray()
        val valid = try {
            PasswordHasher.verifyPassword(
                password = passwordChars,
                saltBase64 = account.saltBase64,
                expectedHashBase64 = account.passwordHashBase64
            )
        } finally {
            passwordChars.fill('\u0000')
        }
        if (!valid) {
            return@withContext Result.failure(IllegalArgumentException("Usuario o clave incorrectos."))
        }

        val session = LocalSession(username = account.username, displayName = account.displayName)
        saveSession(session)
        Result.success(session)
    }

    suspend fun logout() {
        context.authDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_USERNAME)
            prefs.remove(Keys.ACTIVE_DISPLAY_NAME)
        }
    }

    private suspend fun saveSession(session: LocalSession) {
        context.authDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_USERNAME] = session.username
            prefs[Keys.ACTIVE_DISPLAY_NAME] = session.displayName
        }
    }
}
