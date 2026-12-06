dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    implementation(project(":query-builder-jpa"))
    implementation(project(":query-builder-web"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("com.jayway.jsonpath:json-path")
    testImplementation(project(":query-builder-openapi"))
    testImplementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.1.1")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("org.postgresql:postgresql")
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

tasks.withType<Test>().configureEach {
    environment("TESTCONTAINERS_RYUK_DISABLED", "true")
}
