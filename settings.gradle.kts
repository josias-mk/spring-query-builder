rootProject.name = "spring-query-builder"

include("query-builder-core", "query-builder-jpa", "query-builder-jooq", "query-builder-web", "query-builder-openapi", "examples:northwind")

listOf("core", "jpa", "jooq", "web", "openapi").forEach { module ->
    project(":query-builder-$module").projectDir = file(module)
}
