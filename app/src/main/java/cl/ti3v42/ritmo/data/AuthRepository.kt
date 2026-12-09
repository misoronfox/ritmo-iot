package cl.ti3v42.ritmo.data

import android.os.Build
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuthRepository(private val dao: UserDao) {

    data class Session(val username: String)

    private val random = SecureRandom()
    private var fails = 0
    private var lockUntilMs: Long = 0

    suspend fun hasAnyUser(): Boolean = dao.count() > 0

    suspend fun register(username: String, password: String): Result<Session> {
        val u = username.trim()
        if (u.length < 3) return Result.failure(IllegalArgumentException("El usuario debe tener al menos 3 caracteres."))
        if (password.length < 4) return Result.failure(IllegalArgumentException("La clave debe tener al menos 4 caracteres."))
        if (dao.find(u) != null) return Result.failure(IllegalArgumentException("Ese usuario ya existe."))

        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iterations = 120_000
        val hash = pbkdf2(password.toCharArray(), salt, iterations, 256)
        dao.insert(
            UserEntity(
                username = u,
                saltB64 = b64(salt),
                hashB64 = b64(hash),
                iterations = iterations,
                createdAt = System.currentTimeMillis()
            )
        )
        return Result.success(Session(u))
    }

    suspend fun login(username: String, password: String): Result<Session> {
        val now = System.currentTimeMillis()
        if (now < lockUntilMs) {
            val sec = ((lockUntilMs - now) / 1000) + 1
            return Result.failure(IllegalStateException("Bloqueado por intentos fallidos. Espera ${sec}s."))
        }
        val u = username.trim()
        val user = dao.find(u) ?: return fail("Usuario o clave incorrectos.")
        val salt = deb64(user.saltB64)
        val expected = deb64(user.hashB64)
        val got = pbkdf2(password.toCharArray(), salt, user.iterations, expected.size * 8)
        return if (constantTimeEquals(expected, got)) {
            fails = 0
            Result.success(Session(user.username))
        } else {
            fail("Usuario o clave incorrectos.")
        }
    }

    suspend fun deleteAll() {
        dao.deleteAll()
        fails = 0
        lockUntilMs = 0
    }

    private fun fail(msg: String): Result<Session> {
        fails++
        if (fails >= 5) {
            lockUntilMs = System.currentTimeMillis() + 60_000
            fails = 0
        }
        return Result.failure(IllegalArgumentException(msg))
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, keyBits)
        // PBKDF2WithHmacSHA256 está disponible desde API 26; en API 24-25 se usa SHA1.
        val algo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            "PBKDF2WithHmacSHA256"
        } else {
            "PBKDF2WithHmacSHA1"
        }
        return try {
            SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var r = 0
        for (i in a.indices) r = r or (a[i].toInt() xor b[i].toInt())
        return r == 0
    }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun deb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)
}
