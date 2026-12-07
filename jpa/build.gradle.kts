plugins {
    `java-test-fixtures`
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    testFixturesImplementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    api(project(":query-builder-core"))
    api("org.springframework.data:spring-data-jpa")
    api("jakarta.persistence:jakarta.persistence-api")
    compileOnly("org.hibernate.orm:hibernate-core")

    testFixturesApi(project(":examples:northwind"))
    testFixturesApi("org.hibernate.orm:hibernate-core")
    testFixturesApi("org.junit.jupiter:junit-jupiter")
    testFixturesApi("org.assertj:assertj-core")
    testFixturesApi("org.testcontainers:testcontainers-postgresql")
    testFixturesApi("org.testcontainers:testcontainers-mysql")
    testFixturesRuntimeOnly("org.postgresql:postgresql")
    testFixturesRuntimeOnly("com.mysql:mysql-connector-j")

    testImplementation(project(":examples:northwind"))
    testImplementation("org.hibernate.orm:hibernate-core")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.postgresql:postgresql")
}

tasks.withType<Test>().configureEach {
    environment("TESTCONTAINERS_RYUK_DISABLED", "true")
}

dependencies {
    testImplementation("org.testcontainers:testcontainers-mysql")
    testRuntimeOnly("com.mysql:mysql-connector-j")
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
