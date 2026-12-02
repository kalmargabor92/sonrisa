package com.sonrisa.alerting.business.rule.boundary

import com.sonrisa.alerting.business.rule.control.RuleRepository
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import reactor.core.publisher.Mono

/** Admin view: all rules across users, newest first, read-only (rule CRUD is a POC cut). */
@RestController
@RequestMapping("/api/admin/rules")
class AdminRuleController(private val rules: RuleRepository) {

    @GetMapping
    fun list(@RequestParam page: Int?, @RequestParam size: Int?): Mono<PageResponse<RuleResponse>> =
        rules.findPage(PageQuery.of(page, size)).map { result -> result.map(RuleResponse::from) }
}
