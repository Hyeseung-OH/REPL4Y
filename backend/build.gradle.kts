import org.gradle.kotlin.dsl.implementation

plugins {
    java
    id("org.springframework.boot") version "4.0.5"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com"
version = "0.0.1-SNAPSHOT"
description = "repl4y"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // ── Spring Boot Core ────────────
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")

    // ── Database ────────────
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.apache.commons:commons-pool2")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    runtimeOnly("com.mysql:mysql-connector-j")

    // ── Swagger / OpenAPI ────────────
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.0.2")

    // ── Lombok ────────────
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // ── Dev Tools ────────────
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    implementation("org.apache.httpcomponents.client5:httpclient5")

    // ── Test ────────────
    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-redis-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testCompileOnly("org.projectlombok:lombok")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testAnnotationProcessor("org.projectlombok:lombok")
}

// external-api 태그의 테스트는 평소 실행에서 제외된다.
// -PincludeExternalApiTests를 --tests 없이 실행하면 외부 API를 실제로 호출해 비용이 발생한다.
tasks.withType<Test> {
    useJUnitPlatform {
        if (!project.hasProperty("includeExternalApiTests")) {
            excludeTags("external-api")
        }
    }
}
