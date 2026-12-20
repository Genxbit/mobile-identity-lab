package dev.mobileidentitylab.server

data class AgeAssuranceScenarioRequest(val scenario: String? = null)

data class IdentityOperationResponse(
    val simulated: Boolean = true,
    val message: String,
    val authenticated: Boolean = false,
    val sessionStatus: String = "anonymous",
)

class IdentityOperationRequestException(
    message: String,
    val statusCode: Int = 400,
) : RuntimeException(message)
