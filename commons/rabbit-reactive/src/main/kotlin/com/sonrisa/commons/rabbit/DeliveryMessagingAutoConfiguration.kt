package com.sonrisa.commons.rabbit

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter
import org.springframework.amqp.support.converter.MessageConverter
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration
import org.springframework.context.annotation.Bean

/** JSON messages with Spring's ObjectMapper (Kotlin + JSR-310) and the shared base topology. */
@AutoConfiguration(after = [JacksonAutoConfiguration::class])
class DeliveryMessagingAutoConfiguration {

    @Bean
    fun deliveryMessageConverter(objectMapper: ObjectMapper): MessageConverter =
        Jackson2JsonMessageConverter(objectMapper).apply {
            javaTypeMapper = DefaultJackson2JavaTypeMapper().apply { setTrustedPackages(TRUSTED_PACKAGE) }
        }

    @Bean
    fun deliveryBaseTopology(): Declarables = DeliveryTopology.base()

    private companion object {
        const val TRUSTED_PACKAGE = "com.sonrisa.commons.rabbit"
    }
}
