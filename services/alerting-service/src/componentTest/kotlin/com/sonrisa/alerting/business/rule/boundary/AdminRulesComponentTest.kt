package com.sonrisa.alerting.business.rule.boundary

import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.alerting.clientAs
import com.sonrisa.alerting.integration.mongodb.rule.RuleDocument
import com.sonrisa.alerting.quakeRule
import com.sonrisa.commons.mongo.test.EmbeddedMongo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedMongo
class AdminRulesComponentTest {

    @Autowired
    lateinit var context: ApplicationContext

    @Autowired
    lateinit var rules: RuleRepository

    @Autowired
    lateinit var mongo: ReactiveMongoOperations

    private val client: WebTestClient by lazy { clientAs(context) }

    @BeforeEach
    fun clean() {
        mongo.remove(Query(), RuleDocument::class.java).block()
    }

    @Test
    fun `admin rule list shows the rules of all users newest first with owner and condition`() {
        val older = quakeRule("u-1", listOf("c-1"))
        rules.insert(older).block()
        rules.insert(quakeRule("u-2", listOf("c-2"), minMagnitude = 7.0).copy(createdAt = older.createdAt.plusSeconds(60))).block()

        // JSON paths: the sealed `condition` has no type id, so the response isn't read back into RuleResponse.
        client.get().uri("/api/admin/rules").exchange()
            .expectStatus().isOk
            .expectBody()
            .jsonPath("$.total").isEqualTo(2)
            .jsonPath("$.items[0].userId").isEqualTo("u-2")
            .jsonPath("$.items[0].condition.minMagnitude").isEqualTo(7.0)
            .jsonPath("$.items[0].channelIds[0]").isEqualTo("c-2")
            .jsonPath("$.items[1].userId").isEqualTo("u-1")
    }
}
