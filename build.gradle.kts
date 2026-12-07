import com.vanniktech.maven.publish.MavenPublishBaseExtension

plugins {
    id("com.vanniktech.maven.publish") version "0.37.0" apply false
}

subprojects {
    apply(plugin = "java-library")

    group = "io.github.josias-mk"
    version = "0.2.0"

    repositories {
        mavenCentral()
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(17)
        options.compilerArgs.add("-Xlint:all")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}

val published = mapOf(
    "query-builder-core" to "The declaration, the conditions and the validation of what a URL may ask (filter, sort, include, fields), without any database.",
    "query-builder-jpa" to "Turns the reading of a URL into a Spring Data JPA Specification and Sort.",
    "query-builder-jooq" to "Turns the reading of a URL into a jOOQ Condition, sort fields and selected fields.",
    "query-builder-web" to "Gives a Spring MVC controller the reading of the URL as an argument.",
    "query-builder-openapi" to "Describes the filters, sorts, relations and columns a URL may ask in the OpenAPI document of springdoc.",
)

published.forEach { (module, description) ->
    project(":$module") {
        apply(plugin = "com.vanniktech.maven.publish")

        extensions.configure<MavenPublishBaseExtension> {
            publishToMavenCentral()
            signAllPublications()

            pom {
                name.set("Spring Query Builder: ${module.removePrefix("query-builder-")}")
                this.description.set(description)
                inceptionYear.set("2026")
                url.set("https://josias-mk.github.io/spring-query-builder/")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        distribution.set("repo")
                    }
                }
                developers {
                    developer {
                        id.set("josias-mk")
                        name.set("Josias Mekontso")
                        url.set("https://github.com/josias-mk")
                    }
                }
                scm {
                    url.set("https://github.com/josias-mk/spring-query-builder")
                    connection.set("scm:git:git://github.com/josias-mk/spring-query-builder.git")
                    developerConnection.set("scm:git:ssh://git@github.com/josias-mk/spring-query-builder.git")
                }
            }
        }
    }
}
