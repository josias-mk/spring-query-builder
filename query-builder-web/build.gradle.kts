dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    api(project(":query-builder-jpa"))
    api("org.springframework:spring-webmvc")

    testImplementation("org.springframework:spring-test")
    testImplementation("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.hamcrest:hamcrest")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
