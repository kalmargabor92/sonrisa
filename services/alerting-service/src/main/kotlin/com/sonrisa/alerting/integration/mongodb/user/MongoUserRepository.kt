package com.sonrisa.alerting.integration.mongodb.user

import com.sonrisa.alerting.business.user.control.UserRepository
import com.sonrisa.alerting.business.user.entity.Role
import com.sonrisa.alerting.business.user.entity.User
import com.sonrisa.commons.mongo.findPage
import com.sonrisa.commons.web.PageQuery
import com.sonrisa.commons.web.PageResponse
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.domain.Sort
import org.springframework.data.mongodb.core.ReactiveMongoOperations
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.stereotype.Repository
import reactor.core.publisher.Mono

@Repository
class MongoUserRepository(private val mongo: ReactiveMongoOperations) : UserRepository {

    override fun insertIfAbsent(user: User): Mono<User> =
        mongo.insert(UserDocument.from(user))
            .map(UserDocument::toEntity)
            .onErrorResume(DuplicateKeyException::class.java) { Mono.empty() }

    override fun findById(id: String): Mono<User> = mongo.findById(id, UserDocument::class.java).map(UserDocument::toEntity)

    override fun findByEmail(email: String): Mono<User> =
        mongo.findOne(Query(Criteria.where("email").`is`(email)), UserDocument::class.java).map(UserDocument::toEntity)

    override fun existsByRole(role: Role): Mono<Boolean> = mongo.exists(Query(Criteria.where("role").`is`(role)), UserDocument::class.java)

    override fun findPage(page: PageQuery): Mono<PageResponse<User>> =
        mongo.findPage<UserDocument>(Query(), OLDEST_FIRST, page).map { result -> result.map(UserDocument::toEntity) }

    private companion object {
        val OLDEST_FIRST: Sort = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("_id"))
    }
}
