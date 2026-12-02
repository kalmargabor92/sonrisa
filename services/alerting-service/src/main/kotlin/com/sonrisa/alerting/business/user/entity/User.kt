package com.sonrisa.alerting.business.user.entity

import java.time.Instant

enum class Role { USER, ADMIN }

/** `users` in `03-architecture.md` §4. The email is stored trimmed and lower-case, so the unique index is case-insensitive. */
data class User(
    val id: String? = null,
    val email: String,
    val passwordHash: String,
    val role: Role,
    val createdAt: Instant,
)
