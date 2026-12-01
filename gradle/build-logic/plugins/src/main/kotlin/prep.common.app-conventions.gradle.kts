plugins {
    id("org.springframework.boot")
}

// Only the Boot jar is deployed; the plain jar would be a second, unused artifact.
tasks.named<Jar>("jar") {
    enabled = false
}
