package com.sonrisa.alerting.integration.mongodb.user

import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.Indexed
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant

@Document("users")
data class UserDocument(
    @Id val id: String? = null,
    // AC-03.2: one account per email. The service lower-cases the email before saving.
    @Indexed(unique = true) val email: String,
    val passwordHash: String,
    val role: Role,
    val createdAt: Instant,
) {
    fun toEntity() = User(id = id, email = email, passwordHash = passwordHash, role = role, createdAt = createdAt)

    companion object {
        fun from(user: User) =
            UserDocument(id = user.id, email = user.email, passwordHash = user.passwordHash, role = user.role, createdAt = user.createdAt)
    }
}
