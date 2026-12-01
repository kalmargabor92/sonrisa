package com.sonrisa.alerting

import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication

@SpringBootApplication
class AlertingServiceApplication

@Suppress("SpreadOperator")
fun main(args: Array<String>) {
    SpringApplication.run(AlertingServiceApplication::class.java, *args)
}
