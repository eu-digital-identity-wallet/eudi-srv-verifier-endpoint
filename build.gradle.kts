import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.spring)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spotless)
    alias(libs.plugins.kover)
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://maven.waltid.dev/releases")
        mavenContent {
            releasesOnly()
        }
    }
}

dependencies {
    implementation(platform(libs.kotlin.bom))
    implementation(platform(libs.kotlinx.coroutines.bom))
    implementation(platform(libs.kotlinx.serialization.bom))
    implementation(platform(libs.ktor.bom))
    implementation(platform(libs.arrow.stack))
    implementation(platform(libs.spring.boot.dependencies))

    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)

    implementation(libs.arrow.core)
    implementation(libs.arrow.fx.coroutines)
    implementation(libs.arrow.core.serialization)

    implementation(libs.sdjwt)
    implementation(libs.statium)
    implementation(libs.consultation)

    implementation(libs.oauth2.oidc.sdk)
    implementation(libs.bouncy.castle.pkix)
    implementation(libs.tink)

    implementation(libs.waltid.mdoc.credentials)
    implementation(libs.kotlinx.datetime)
    implementation(libs.cose.java)

    implementation(libs.zxing)
    implementation(libs.uri.kmp)
    implementation(libs.aedile.core)

    implementation(libs.spring.boot.starter.webflux)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.thymeleaf)
    implementation(libs.webjars.locator.lite)
    implementation(libs.swagger.ui)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.reactor.kotlin.extensions)
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlinx.coroutines.reactor)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.webtestclient)
}

kotlin {
    jvmToolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
        vendor = JvmVendorSpec.ADOPTIUM
        implementation = JvmImplementation.VENDOR_SPECIFIC
    }

    target {
        compilerOptions {
            jvmTarget = JvmTarget.fromTarget(libs.versions.java.get())
            optIn.addAll(
                "kotlin.contracts.ExperimentalContracts",
                "kotlinx.serialization.ExperimentalSerializationApi",
            )
            freeCompilerArgs.addAll(
                "-Xjsr305=strict",
            )
        }
    }
}

tasks.test {
    useJUnitPlatform()
}

springBoot {
    buildInfo()
}

tasks.bootJar {
    exclude("application-develop.properties", "keystore.jks", "trusted-issuers.jks")
}

tasks.jar {
    exclude("application-develop.properties", "keystore.jks", "trusted-issuers.jks")
}

tasks.named<BootBuildImage>("bootBuildImage") {
    imageName = "$group/${project.name}"
    publish = false
    environment = System.getenv()

    builder = "paketobuildpacks/ubuntu-resolute-builder:latest"
    runImage = "paketobuildpacks/ubuntu-resolute-run:latest"

    docker {
        val environment = environment.get()
        publishRegistry {
            environment["REGISTRY_URL"]?.let { url = it }
            environment["REGISTRY_USERNAME"]?.let { username = it }
            environment["REGISTRY_PASSWORD"]?.let { password = it }
        }
        environment["DOCKER_METADATA_OUTPUT_TAGS"]?.let { tagStr ->
            tags = tagStr.split(delimiters = arrayOf("\n", " ")).onEach { println("Tag: $it") }
        }
    }
}

spotless {
    val ktlintVersion = libs.versions.ktlint.get()

    kotlin {
        ktlint(ktlintVersion)
        licenseHeaderFile("FileHeader.txt")
    }

    kotlinGradle {
        ktlint(ktlintVersion)
    }
}
