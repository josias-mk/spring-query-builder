dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))

    api(project(":query-builder-core"))
    api("org.springframework:spring-webmvc")
    compileOnly(project(":query-builder-jpa"))
    compileOnly("jakarta.persistence:jakarta.persistence-api")

    testImplementation(project(":query-builder-jpa"))
    testImplementation("org.springframework:spring-test")
    testImplementation("jakarta.servlet:jakarta.servlet-api")
    testImplementation("org.hamcrest:hamcrest")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
