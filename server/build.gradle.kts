plugins {
    kotlin("jvm")
    application
}

application {
    mainClass.set("io.ktor.server.netty.EngineMain")
}

dependencies {
    implementation("io.ktor:ktor-server-core-jvm:3.6.0")
    implementation("io.ktor:ktor-server-netty-jvm:3.6.0")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:3.6.0")
    implementation("io.ktor:ktor-serialization-gson-jvm:3.6.0")
    implementation("de.mkammerer:argon2-jvm:2.12")
    implementation("com.yubico:webauthn-server-core:2.10.1")
    implementation("com.nimbusds:nimbus-jose-jwt:10.11.1")
    implementation("com.github.bastiaanjansen:otp-java:3.0.0")
    implementation("com.squareup.okhttp3:okhttp:5.3.0")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host-jvm:3.6.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.3.0")
    testImplementation("com.squareup.okhttp3:okhttp-tls:5.3.0")
}
