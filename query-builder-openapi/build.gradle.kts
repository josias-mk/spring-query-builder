dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    api(project(":query-builder-web"))
    compileOnly("org.springdoc:springdoc-openapi-starter-common:3.1.1")
    compileOnly("org.springframework.boot:spring-boot-autoconfigure")

    testImplementation("org.springdoc:springdoc-openapi-starter-common:3.1.1")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
