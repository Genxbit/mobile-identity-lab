package dev.mobileidentitylab.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.post

fun Route.identityRoutes(
    simulatedService: IdentityOperationService,
    emailIdentityService: EmailIdentityService,
    passkeyService: PasskeyService,
    federatedIdentityService: FederatedIdentityService,
    labControlsEnabled: Boolean,
) {
    post("/api/v1/auth/register") {
        respondIdentity { call.respond(emailIdentityService.register(call.receive<CredentialRequest>())) }
    }
    post("/api/v1/auth/login") {
        respondIdentity { call.respond(emailIdentityService.login(call.receive<CredentialRequest>())) }
    }
    post("/api/v1/auth/email/verify") {
        respondIdentity {
            call.respond(emailIdentityService.verifyEmail(call.bearerToken(), call.receive<EmailVerificationRequest>()))
        }
    }
    get("/api/v1/session") {
        respondIdentity { call.respond(emailIdentityService.session(call.bearerToken())) }
    }
    post("/api/v1/session/refresh") {
        respondIdentity { call.respond(emailIdentityService.refresh(call.receive<RefreshRequest>())) }
    }
    post("/api/v1/session/logout") {
        respondIdentity { call.respond(emailIdentityService.logout(call.bearerToken())) }
    }
    post("/api/v1/mfa/enrollment") {
        respondIdentity { call.respond(emailIdentityService.enrollMfa(call.bearerToken())) }
    }
    post("/api/v1/mfa/enrollment/confirm") {
        respondIdentity { call.respond(emailIdentityService.confirmMfaEnrollment(call.bearerToken(), call.receive())) }
    }
    post("/api/v1/mfa/verify") {
        respondIdentity { call.respond(emailIdentityService.verifyMfa(call.receive())) }
    }
    post("/api/v1/account-recovery") {
        respondIdentity { call.respond(emailIdentityService.startRecovery(call.receive())) }
    }
    post("/api/v1/account-recovery/complete") {
        respondIdentity { call.respond(emailIdentityService.completeRecovery(call.receive())) }
    }
    get("/api/v1/profile") {
        respondIdentity { call.respond(emailIdentityService.profile(call.bearerToken())) }
    }

    post("/api/v1/passkeys/registration/options") {
        respondIdentity { call.respond(passkeyService.registrationOptions(call.bearerToken())) }
    }
    post("/api/v1/passkeys/registration/verify") {
        respondIdentity { call.respond(passkeyService.verifyRegistration(call.bearerToken(), call.receive())) }
    }
    post("/api/v1/passkeys/authentication/options") {
        respondIdentity { call.respond(passkeyService.authenticationOptions()) }
    }
    post("/api/v1/passkeys/authentication/verify") {
        respondIdentity { call.respond(passkeyService.verifyAuthentication(call.receive())) }
    }

    post("/api/v1/providers/google/nonce") {
        respondIdentity { call.respond(federatedIdentityService.createGoogleNonce()) }
    }
    post("/api/v1/providers/google/sign-in") {
        respondIdentity { call.respond(federatedIdentityService.signInWithGoogle(call.receive())) }
    }
    post("/api/v1/providers/facebook/sign-in") {
        respondIdentity { call.respond(federatedIdentityService.signInWithFacebook(call.receive())) }
    }
    post("/api/v1/providers/oidc/nonce") {
        respondIdentity { call.respond(federatedIdentityService.createOidcNonce()) }
    }
    post("/api/v1/providers/oidc/sign-in") {
        respondIdentity { call.respond(federatedIdentityService.signInWithOidc(call.receive())) }
    }

    post("/api/v1/lab/session/expire") {
        respondLabControl(labControlsEnabled) { call.respond(emailIdentityService.expire(call.bearerToken())) }
    }
    post("/api/v1/lab/session/revoke") {
        respondLabControl(labControlsEnabled) { call.respond(emailIdentityService.logout(call.bearerToken())) }
    }
    post("/api/v1/lab/reset") {
        respondLabControl(labControlsEnabled) {
            simulatedService.reset()
            passkeyService.reset()
            federatedIdentityService.reset()
            call.respond(emailIdentityService.reset())
        }
    }

    post(IdentityOperation.EMAIL_CHANGE.path) {
        respondIdentity { call.respond(emailIdentityService.requestEmailChange(call.bearerToken(), call.receive())) }
    }
    post(IdentityOperation.EMAIL_VERIFY.path) {
        respondIdentity { call.respond(emailIdentityService.confirmEmailChange(call.bearerToken(), call.receive())) }
    }

    IdentityOperation.entries
        .filterNot { it in EXPLICITLY_ROUTED_ACTIONS }
        .forEach { action ->
            if (action.method == "GET") {
                get(action.path) { routeSimulatedAction(simulatedService, action, labControlsEnabled) }
            } else {
                post(action.path) { routeSimulatedAction(simulatedService, action, labControlsEnabled) }
            }
        }
}

private suspend fun RoutingContext.routeSimulatedAction(
    service: IdentityOperationService,
    action: IdentityOperation,
    labControlsEnabled: Boolean,
) {
    if (action in LAB_ONLY_ACTIONS && !labControlsEnabled) {
        call.respond(HttpStatusCode.NotFound, IdentityOperationResponse(message = "Lab controls are disabled"))
    } else {
        respondSimulatedAction(service, action)
    }
}

private suspend fun RoutingContext.respondLabControl(
    enabled: Boolean,
    operation: suspend () -> Unit,
) {
    if (!enabled) call.respond(HttpStatusCode.NotFound, IdentityOperationResponse(message = "Lab controls are disabled"))
    else respondIdentity(operation)
}

private suspend fun RoutingContext.respondIdentity(operation: suspend () -> Unit) {
    try {
        operation()
    } catch (error: IdentityOperationRequestException) {
        call.respond(
            HttpStatusCode.fromValue(error.statusCode),
            IdentityOperationResponse(simulated = false, message = error.message ?: "Invalid identity request"),
        )
    }
}

private suspend fun RoutingContext.respondSimulatedAction(
    service: IdentityOperationService,
    action: IdentityOperation,
) {
    try {
        val request = if (action in NO_BODY_ACTIONS) IdentityOperationRequest()
        else call.receive<IdentityOperationRequest>()
        call.respond(service.execute(action, request))
    } catch (error: IdentityOperationRequestException) {
        call.respond(HttpStatusCode.BadRequest, IdentityOperationResponse(message = error.message ?: "Invalid identity operation request"))
    }
}

private fun ApplicationCall.bearerToken(): String? =
    request.headers["Authorization"]?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")

private val EXPLICITLY_ROUTED_ACTIONS = setOf(
    IdentityOperation.EMAIL_CHANGE,
    IdentityOperation.EMAIL_VERIFY,
    IdentityOperation.REGISTER,
    IdentityOperation.LOGIN,
    IdentityOperation.PASSKEY_REGISTRATION_OPTIONS,
    IdentityOperation.PASSKEY_REGISTRATION_VERIFY,
    IdentityOperation.PASSKEY_AUTHENTICATION_OPTIONS,
    IdentityOperation.PASSKEY_AUTHENTICATION_VERIFY,
    IdentityOperation.SESSION,
    IdentityOperation.REFRESH,
    IdentityOperation.LOGOUT,
    IdentityOperation.PROFILE,
    IdentityOperation.RESET,
    IdentityOperation.EXPIRE_SESSION,
    IdentityOperation.REVOKE_SESSION,
)

private val LAB_ONLY_ACTIONS = setOf(IdentityOperation.CAPABILITIES)

private val NO_BODY_ACTIONS = setOf(IdentityOperation.SESSION, IdentityOperation.CAPABILITIES, IdentityOperation.PROFILE)
