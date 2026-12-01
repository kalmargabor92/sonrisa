package com.sonrisa.commons.mongo

import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Query
import reactor.core.publisher.Mono

/** Runs [query] as one sorted page plus a count of all matches. */
fun <T : Any> ReactiveMongoOperations.findPage(
    query: Query,
    sort: Sort,
    page: PageQuery,
    type: Class<T>,
): Mono<PageResponse<T>> {
    val items = find(Query.of(query).with(sort).skip(page.offset).limit(page.size), type).collectList()
    val total = count(Query.of(query), type)
    return Mono.zip(items, total) { list, count -> PageResponse(list, page.page, page.size, count) }
}

inline fun <reified T : Any> ReactiveMongoOperations.findPage(
    query: Query,
    sort: Sort,
    page: PageQuery,
): Mono<PageResponse<T>> = findPage(query, sort, page, T::class.java)
