package com.sonrisa.alerting.business.user.boundary

import com.sonrisa.alerting.business.user.control.UserService
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

/** AC-02.4: creates the first ADMIN from `ADMIN_EMAIL` / `ADMIN_PASSWORD` on startup, if no ADMIN exists yet. */
@Component
class AdminSeeder(
    private val users: UserService,
    @Value("\${alerting.admin.email:}") private val email: String,
    @Value("\${alerting.admin.password:}") private val password: String,
) : ApplicationRunner {

    override fun run(args: ApplicationArguments) {
        users.seedAdmin(email, password).block()
    }
}
