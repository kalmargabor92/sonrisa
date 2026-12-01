package com.sonrisa.notification

import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication

@SpringBootApplication
class NotificationServiceApplication

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    SpringApplication.run(NotificationServiceApplication::class.java, *args)
}
