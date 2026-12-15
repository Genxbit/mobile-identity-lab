package dev.mobileidentitylab.domain.model

sealed interface BackendConnectionStatus {
    data class Available(val httpCode: Int) : BackendConnectionStatus
    data class Unavailable(val description: String) : BackendConnectionStatus
}
