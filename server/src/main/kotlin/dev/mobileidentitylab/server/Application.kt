package dev.mobileidentitylab.server

import io.ktor.http.ContentType
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.serialization.gson.gson

fun Application.module(
    service: IdentityOperationService = StubIdentityOperationService(),
    emailIdentityService: EmailIdentityService = InMemoryEmailIdentityService(),
    passkeyService: PasskeyService = InMemoryPasskeyService(emailIdentityService),
    federatedIdentityService: FederatedIdentityService = ConfiguredFederatedIdentityService(emailIdentityService),
    labControlsEnabled: Boolean = System.getenv("APP_ENV") == "development" && System.getenv("LAB_CONTROLS_ENABLED") == "true",
) {
    install(ContentNegotiation) { gson() }
    routing {
        get("/health") { call.respondText("""{"status":"ok"}""", ContentType.Application.Json) }
        identityRoutes(service, emailIdentityService, passkeyService, federatedIdentityService, labControlsEnabled)
    }
}
