import org.gradle.kotlin.dsl.assign
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import uk.gov.justice.digital.hmpps.gradle.PortForwardRDSTask
import uk.gov.justice.digital.hmpps.gradle.PortForwardRedisTask
import uk.gov.justice.digital.hmpps.gradle.RevealSecretsTask

plugins {
  id("uk.gov.justice.hmpps.gradle-spring-boot") version "11.1.2"
  kotlin("plugin.jpa") version "2.4.21"
  kotlin("plugin.spring") version "2.4.21"
  idea
  id("org.springdoc.openapi-gradle-plugin") version "2.1.0"
}

// The HMPPS plugin pins OpenTelemetry to 1.65.0. Keep it aligned with the Kotlin extension.
extra["opentelemetry.version"] = "1.68.0"

configurations {
  testImplementation { exclude(group = "org.junit.vintage") }
}

dependencies {
  implementation("uk.gov.justice.service.hmpps:hmpps-kotlin-spring-boot-starter:3.1.0")
  implementation("uk.gov.justice.service.hmpps:hmpps-sqs-spring-boot-starter:7.6.0")
  implementation("org.springframework.boot:spring-boot-starter-webflux")
  implementation("org.springframework.boot:spring-boot-starter-data-jpa") {
    // The entities use annotations, so the JAXB implementation is unnecessary for JPA.
    exclude(group = "org.glassfish.jaxb", module = "jaxb-runtime")
  }
  implementation("org.springframework.boot:spring-boot-starter-flyway")
  implementation("org.springframework.boot:spring-boot-starter-security")
  implementation("org.springframework.boot:spring-boot-starter-webclient")
  implementation("org.springframework.security:spring-security-access")
  implementation("org.springframework.boot:spring-boot-starter-validation")
  implementation("io.opentelemetry.instrumentation:opentelemetry-instrumentation-annotations:2.34.0")
  implementation("io.opentelemetry:opentelemetry-extension-kotlin")

  runtimeOnly("org.flywaydb:flyway-database-postgresql")
  implementation("com.zaxxer:HikariCP:7.1.0")
  runtimeOnly("org.postgresql:postgresql:42.7.15")
  implementation("com.fasterxml.uuid:java-uuid-generator:5.2.0")
  implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0")

  testImplementation("uk.gov.justice.service.hmpps:hmpps-kotlin-spring-boot-starter-test:3.1.0")
  testImplementation("uk.gov.justice.service.hmpps:hmpps-subject-access-request-test-support:2.10.0")
  testImplementation("org.springframework.boot:spring-boot-starter-webclient-test")
  testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
  testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
  testImplementation("org.wiremock:wiremock-standalone:3.13.2")

  testImplementation("com.pauldijou:jwt-core_2.11:5.0.0")
  testImplementation("org.awaitility:awaitility-kotlin:4.3.0")
  testImplementation("org.mockito:mockito-inline:5.2.0")
  testImplementation("io.swagger.parser.v3:swagger-parser:2.1.49") {
    exclude(group = "io.swagger.core.v3")
  }
  testImplementation("org.springframework.security:spring-security-test")
  testImplementation("io.opentelemetry:opentelemetry-sdk-testing")
  testImplementation("org.testcontainers:testcontainers-localstack:2.0.5")
  testImplementation("org.testcontainers:testcontainers-postgresql:2.0.5")
}

kotlin {
  jvmToolchain(25)
  compilerOptions {
    // cannot validate items within lists without this
    // cf. https://youtrack.jetbrains.com/issue/KT-67909/Resolve-inconsistencies-with-Java-in-emitting-JVM-type-annotations
    freeCompilerArgs.addAll(
      "-Xwhen-guards",
      "-Xannotation-default-target=param-property",
      "-Xemit-jvm-type-annotations",
    )
  }
}

java {
  sourceCompatibility = JavaVersion.VERSION_25
  targetCompatibility = JavaVersion.VERSION_25
}

tasks {
  register<PortForwardRDSTask>("portForwardRDS") {
    namespacePrefix = "hmpps-incident-reporting"
  }

  register<PortForwardRedisTask>("portForwardRedis") {
    namespacePrefix = "hmpps-incident-reporting"
  }

  register<RevealSecretsTask>("revealSecrets") {
    namespacePrefix = "hmpps-incident-reporting"
  }

  withType<KotlinCompile> {
    compilerOptions.jvmTarget = JvmTarget.JVM_25
  }

  // Schema documentation helpers - see .github/workflows/schema-spy.yml. These build the database and
  // export the reference data for the data dictionary, and are not part of the normal suite.
  test {
    if (project.hasProperty("init-db")) {
      include("**/InitialiseDatabase.class", "**/ExportReferenceData.class")
      systemProperty("referenceDataOutput", project.findProperty("referenceDataOutput") ?: "reference-data.csv")
    } else {
      exclude("**/InitialiseDatabase.class", "**/ExportReferenceData.class")
    }
  }
}

allOpen {
  annotation("uk.gov.justice.digital.hmpps.incidentreporting.jpa.helper.EntityOpen")
}

openApi {
  customBootRun.args.set(listOf("--spring.profiles.active=dev,localstack"))
}
