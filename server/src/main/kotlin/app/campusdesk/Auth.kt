package app.campusdesk

import at.favre.lib.crypto.bcrypt.BCrypt
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.JWTVerifier
import io.ktor.http.HttpStatusCode
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

class AppException(val status: HttpStatusCode, message: String) : RuntimeException(message)

object Passwords {
    fun hash(raw: String): String = BCrypt.withDefaults().hashToString(12, raw.toCharArray())

    fun matches(raw: String, hash: String): Boolean =
        BCrypt.verifyer().verify(raw.toCharArray(), hash).verified
}

class JwtService(secret: String, private val days: Long = 7) {
    private val algorithm = Algorithm.HMAC256(secret)

    fun sign(userId: String): String =
        JWT.create()
            .withIssuer(ISSUER)
            .withClaim("uid", userId)
            .withExpiresAt(Date.from(Instant.now().plus(days, ChronoUnit.DAYS)))
            .sign(algorithm)

    fun verifier(): JWTVerifier = JWT.require(algorithm).withIssuer(ISSUER).build()

    companion object {
        const val ISSUER = "campusdesk"
    }
}
