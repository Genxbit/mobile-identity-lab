package dev.mobileidentitylab.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.serialization.gson.gson

fun Application.module(
    service: IdentityOperationService = StubIdentityOperationService(),
    labControlsEnabled: Boolean = System.getenv("APP_ENV") == "development" && System.getenv("LAB_CONTROLS_ENABLED") == "true",
) {
    install(ContentNegotiation) { gson() }
    routing {
        get("/health") { call.respondText("""{"status":"ok"}""", ContentType.Application.Json) }
        IdentityOperation.entries.forEach { action ->
            if (action in LAB_ONLY_ACTIONS) {
                if (action.method == "GET") {
                    get(action.path) {
                        if (!labControlsEnabled) call.respond(HttpStatusCode.NotFound, IdentityOperationResponse(message = "Lab controls are disabled"))
                        else respondAction(service, action)
                    }
                } else {
                    post(action.path) {
                        if (!labControlsEnabled) call.respond(HttpStatusCode.NotFound, IdentityOperationResponse(message = "Lab controls are disabled"))
                        else respondAction(service, action)
                    }
                }
            } else if (action.method == "GET") {
                get(action.path) { respondAction(service, action) }
            } else {
                post(action.path) { respondAction(service, action) }
            }
        }
    }
}

private suspend fun io.ktor.server.routing.RoutingContext.respondAction(
    service: IdentityOperationService,
    action: IdentityOperation,
) {
    try {
        val request = if (action == IdentityOperation.SESSION || action == IdentityOperation.CAPABILITIES || action == IdentityOperation.PROFILE) {
            IdentityOperationRequest()
        } else call.receive<IdentityOperationRequest>()
        call.respond(service.execute(action, request))
    } catch (error: IdentityOperationRequestException) {
        call.respond(HttpStatusCode.BadRequest, IdentityOperationResponse(message = error.message ?: "Invalid identity operation request"))
    }
}

private val LAB_ONLY_ACTIONS = setOf(
    IdentityOperation.EXPIRE_SESSION,
    IdentityOperation.REVOKE_SESSION,
    IdentityOperation.CAPABILITIES,
    IdentityOperation.RESET,
)
