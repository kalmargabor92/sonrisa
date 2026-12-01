package com.sonrisa.commons.web

/** One page of a list endpoint. `total` is the number of matching items across all pages. */
data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val total: Long,
) {
    fun <R> map(transform: (T) -> R): PageResponse<R> = PageResponse(items.map(transform), page, size, total)
}
