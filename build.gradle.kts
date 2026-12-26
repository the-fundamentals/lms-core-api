plugins {
    java
    id("org.springframework.boot") version "4.1.1"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.10.2"
    id("org.openapi.generator") version "7.25.0"
}

group = "tech.sangdang"
version = "0.0.1-SNAPSHOT"
description = "lms-core-api"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

spotless {
    java {
        target("src/**/*.java")
        removeUnusedImports()
        googleJavaFormat("1.35.0")
    }
}

openApiGenerate {
    inputSpec.set("$projectDir/openapi/openapi.yml")
    validateSpec.set(true)
    generatorName.set("spring")
    outputDir.set("$projectDir/build/generated/openapi")
    packageName.set("tech.sangdang.lmscoreapi.generated")
    apiPackage.set("tech.sangdang.lmscoreapi.generated.api")
    modelPackage.set("tech.sangdang.lmscoreapi.generated.model")
    configOptions.set(
        mapOf(
            "performBeanValidation" to "true",
            "useSpringBuiltInValidation" to "true",
            "documentationProvider" to "springdoc",
            "generateBuilders" to "true",
            "generateGenericResponseEntity" to "true",
            "interfaceOnly" to "true",
            "useTags" to "true",
            "library" to "spring-boot",
            "useSpringBoot4" to "true",
            "useJackson3" to "true",
            "useJspecify" to "true",
            "basePackage" to "tech.sangdang.lmscoreapi.generated",
            "apiPackage" to "tech.sangdang.lmscoreapi.generated.api",
            "modelPackage" to "tech.sangdang.lmscoreapi.generated.model"
        )
    )
}

sourceSets {
    main {
        java {
            srcDirs("build/generated/openapi/src/main/java")
        }
    }
}

repositories {
    mavenCentral()
}

val mapstructVersion = project.property("mapstructVersion") as String
val springdocVersion = project.property("springdocVersion") as String
val openapiJacksonNullableVersion = project.property("openapiJacksonNullableVersion") as String
val awsSdkVersion = project.property("awsSdkVersion") as String
val springCloudAwsVersion = project.property("springCloudAwsVersion") as String
val iCal4jVersion = project.property("iCal4jVersion") as String
val awsJdbcWrapper = project.property("awsJdbcWrapper") as String

dependencies {
    // Spring Boot starters
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    // API docs / OpenAPI
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    implementation("org.openapitools:jackson-databind-nullable:$openapiJacksonNullableVersion")

    // AWS
    implementation(platform("software.amazon.awssdk:bom:$awsSdkVersion"))
    implementation("software.amazon.awssdk:s3")
    implementation("software.amazon.awssdk:signin")
    implementation("software.amazon.jdbc:aws-advanced-jdbc-wrapper:$awsJdbcWrapper")

    // Spring Cloud AWS
    implementation(platform("io.awspring.cloud:spring-cloud-aws-dependencies:$springCloudAwsVersion"))
    implementation("io.awspring.cloud:spring-cloud-aws-starter-parameter-store:$springCloudAwsVersion")

    // Misc libs
    implementation("org.mnode.ical4j:ical4j:$iCal4jVersion")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    // Lombok / MapStruct (compile-time)
    compileOnly("org.projectlombok:lombok")
    compileOnly("org.mapstruct:mapstruct:$mapstructVersion")
    annotationProcessor("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")
    annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")

    // Dev tools
    //    developmentOnly("org.springframework.boot:spring-boot-devtools")

    // Database
    implementation("org.postgresql:postgresql")

    // Test
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.security:spring-security-test")
    testCompileOnly("org.projectlombok:lombok")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testAnnotationProcessor("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")
    testAnnotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")
}

// Copy the openapi.yml file from `root` to `resources`
tasks.named<ProcessResources>("processResources") {
    from(rootProject.file("openapi/openapi.yml")) {
        into("openapi")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.compileJava {
    dependsOn(tasks.openApiGenerate)
}

tasks.named("openApiGenerate") {
    dependsOn(tasks.named("spotlessJava"))
}

// Setup for gradle bootBuildImage command
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootBuildImage>("bootBuildImage") {
    imagePlatform.set("linux/arm64") // IMPORTANT: This workflow builds images to arm64 only

    environment.set(
        mapOf(
            "BP_JVM_VERSION" to "25"
        )
    )

    publish.set(true)
    docker {
        publishRegistry {
            username.set(System.getenv("GH_REGISTRY_USER"))
            password.set(System.getenv("GH_REGISTRY_PASSWORD"))
        }
    }
}