package dev.mobileidentitylab.server

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.serialization.gson.gson

private data class HealthResponse(val labControlsEnabled: Boolean, val status: String = "ok")

fun Application.module(
    service: IdentityOperationService = StubIdentityOperationService(),
    emailIdentityService: EmailIdentityService = InMemoryEmailIdentityService(),
    passkeyService: PasskeyService = InMemoryPasskeyService(emailIdentityService),
    federatedIdentityService: FederatedIdentityService = ConfiguredFederatedIdentityService(emailIdentityService),
    labControlsEnabled: Boolean = System.getenv("APP_ENV") == "development" && System.getenv("LAB_CONTROLS_ENABLED") == "true",
) {
    install(ContentNegotiation) { gson() }
    routing {
        get("/health") { call.respond(HealthResponse(labControlsEnabled)) }
        identityRoutes(service, emailIdentityService, passkeyService, federatedIdentityService, labControlsEnabled)
    }
}
