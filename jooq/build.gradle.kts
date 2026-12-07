dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    api(project(":query-builder-core"))
    api("org.jooq:jooq")

    testImplementation(testFixtures(project(":query-builder-jpa")))
    testImplementation(project(":examples:northwind"))
    testImplementation("org.hibernate.orm:hibernate-core")
    testImplementation(project(":query-builder-web"))
    testImplementation("org.springframework:spring-test")
    testImplementation("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.postgresql:postgresql")
    testRuntimeOnly("com.mysql:mysql-connector-j")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

tasks.withType<Test>().configureEach {
    environment("TESTCONTAINERS_RYUK_DISABLED", "true")
}

val testMysql by tasks.registering(Test::class) {
    description = "Runs the integration tests against MySQL"
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    systemProperty("db", "mysql")
    environment("TESTCONTAINERS_RYUK_DISABLED", "true")
    shouldRunAfter(tasks.named("test"))
}
