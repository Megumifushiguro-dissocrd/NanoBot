package com.nanobot.data.repo

import android.content.Context
import com.nanobot.core.util.Security
import com.nanobot.data.BotDao
import com.nanobot.data.BotEntity
import com.nanobot.data.SettingDao
import com.nanobot.data.UserDao
import com.nanobot.data.UserEntity
import java.util.concurrent.ConcurrentHashMap

/** Raised when the user types the wrong 8-digit code. UI shows a red warning popup. */
class WrongCodeException : Exception("That code is not correct. Try again.")

/**
 * Local-first authentication.
 *
 * Nano Bot has no cloud: passwords are PBKDF2-hashed on this device and the
 * 8-digit verification code is generated + shown right here instead of being
 * emailed (sending email would require a server). "Sign in with Google" is a
 * local shortcut unless the user configures real OAuth credentials.
 */
class AuthRepository(
    private val context: Context,
    private val userDao: UserDao,
    private val botDao: BotDao,
    private val settingDao: SettingDao
) {

    /** userId -> pending 8-digit code. In-memory on purpose. */
    private val pendingCodes = ConcurrentHashMap<Long, String>()

    // ---------------------------------------------------------------- signup

    suspend fun signup(username: String, email: String, password: String): Result<UserEntity> {
        val u = username.trim()
        val e = email.trim().lowercase()
        if (u.length < 3) return Result.failure(Exception("Username must be at least 3 characters."))
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            return Result.failure(Exception("That email address does not look right."))
        }
        if (password.length < 6) return Result.failure(Exception("Password must be at least 6 characters."))
        if (userDao.getByUsername(u) != null) return Result.failure(Exception("That username is already taken on this device."))
        if (userDao.getByEmail(e) != null) return Result.failure(Exception("An account with that email already exists on this device."))

        val salt = Security.newSalt()
        val id = userDao.insert(
            UserEntity(
                username = u,
                email = e,
                passwordHash = Security.hashPassword(password, salt),
                salt = salt
            )
        )
        val user = userDao.getById(id) ?: return Result.failure(Exception("Signup failed."))
        pendingCodes[id] = Security.generateEightDigitCode()
        return Result.success(user)
    }

    /** The code shown on the verify screen (device-only auth, no email involved). */
    fun peekCode(userId: Long): String? = pendingCodes[userId]

    suspend fun resendCode(userId: Long): String {
        val code = Security.generateEightDigitCode()
        pendingCodes[userId] = code
        return code
    }

    // ------------------------------------------------------------- verification

    suspend fun verifyCode(userId: Long, input: String): Result<UserEntity> {
        val user = userDao.getById(userId) ?: return Result.failure(Exception("Account not found."))
        val expected = pendingCodes[userId]
            ?: pendingCodes.also { it[userId] = Security.generateEightDigitCode() }[userId]!!
        if (input.trim() != expected) {
            return Result.failure(WrongCodeException())
        }
        pendingCodes.remove(userId)
        val verified = user.copy(verified = true)
        userDao.update(verified)
        setCurrentUser(verified.id)
        return Result.success(verified)
    }

    // ------------------------------------------------------------------- login

    suspend fun login(identifier: String, password: String): Result<UserEntity> {
        val id = identifier.trim()
        val user = userDao.getByUsername(id) ?: userDao.getByEmail(id.lowercase())
            ?: return Result.failure(Exception("No account with that username or email on this device."))
        val hash = user.passwordHash
        val salt = user.salt
        if (hash == null || salt == null || !Security.verifyPassword(password, salt, hash)) {
            return Result.failure(Exception("Wrong password."))
        }
        if (!user.verified) {
            pendingCodes[user.id] = Security.generateEightDigitCode()
            return Result.success(user) // UI routes to verify screen
        }
        setCurrentUser(user.id)
        return Result.success(user)
    }

    /**
     * "Login with Google" / "Sign up with Google".
     *
     * Without a configured OAuth client this creates/opens a local Google-style
     * account entirely on-device. Drop in Credential Manager + your client ID
     * to make it a real Google sign-in (see README).
     */
    suspend fun loginWithGoogle(email: String, username: String): Result<UserEntity> {
        val e = email.trim().lowercase()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            return Result.failure(Exception("That Google email does not look right."))
        }
        val existing = userDao.getByEmail(e)
        if (existing != null) {
            setCurrentUser(existing.id)
            return Result.success(existing)
        }
        var finalName = username.trim().ifBlank { e.substringBefore("@") }
        while (userDao.getByUsername(finalName) != null) finalName += "_" + (100..999).random()
        val id = userDao.insert(
            UserEntity(
                username = finalName,
                email = e,
                isGoogle = true,
                verified = true
            )
        )
        val user = userDao.getById(id) ?: return Result.failure(Exception("Google sign-in failed."))
        setCurrentUser(user.id)
        return Result.success(user)
    }

    // ------------------------------------------------------------ org + Nano DM

    /**
     * Final step of onboarding: set the organization name, mark verified and
     * seed the user's personal agent "Nano", who then sends the first DM.
     */
    suspend fun completeSetup(userId: Long, orgName: String): Result<UserEntity> {
        val user = userDao.getById(userId) ?: return Result.failure(Exception("Account not found."))
        val name = orgName.trim().ifBlank { "Neo" }
        val updated = user.copy(orgName = name, verified = true)
        userDao.update(updated)
        seedNanoBot(userId)
        setCurrentUser(userId)
        return Result.success(updated)
    }

    private suspend fun seedNanoBot(ownerId: Long) {
        if (botDao.getByName(ownerId, "Nano") != null) return
        botDao.insert(
            BotEntity(
                ownerId = ownerId,
                name = "Nano",
                description = "Your personal agent. Always here, runs entirely on your device.",
                systemPrompt = NANO_SYSTEM_PROMPT,
                canNetwork = true,
                canTalkToBots = true
            )
        )
    }

    // ------------------------------------------------------------------ users

    suspend fun findByUsername(username: String): UserEntity? =
        userDao.getByUsername(username.trim())

    suspend fun currentUser(): UserEntity? {
        val id = settingDao.get(SettingsRepository.KEY_CURRENT_USER)?.toLongOrNull() ?: return null
        return userDao.getById(id)
    }

    suspend fun setCurrentUser(userId: Long?) {
        if (userId == null) settingDao.remove(SettingsRepository.KEY_CURRENT_USER)
        else settingDao.set(com.nanobot.data.SettingEntity(SettingsRepository.KEY_CURRENT_USER, userId.toString()))
    }

    suspend fun logout() = setCurrentUser(null)

    companion object {
        const val NANO_SYSTEM_PROMPT =
            "You are Nano, the user's personal agent inside the Nano Bot app. " +
                "Everything runs on their device. Be concise, sharp and friendly. " +
                "You can remember that the user belongs to their organization. " +
                "If you truly need an answer from the user to continue a task, " +
                "write a line starting with [[ASK_USER]] followed by your question."
    }
}