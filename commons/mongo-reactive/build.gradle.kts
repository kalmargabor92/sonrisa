plugins {
    id("prep.module.library")
    id("prep.lang.kotlin-conventions")
}

dependencies {
    // Both appear in the public API of findPage (ReactiveMongoOperations, PageQuery, PageResponse).
    api(libs.spring.boot.starter.data.mongodb.reactive)
    api(project(":commons:web"))
}
