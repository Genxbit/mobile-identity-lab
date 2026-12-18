package dev.mobileidentitylab.server

import com.yubico.webauthn.CredentialRepository
import com.yubico.webauthn.FinishAssertionOptions
import com.yubico.webauthn.FinishRegistrationOptions
import com.yubico.webauthn.RegisteredCredential
import com.yubico.webauthn.RelyingParty
import com.yubico.webauthn.StartAssertionOptions
import com.yubico.webauthn.StartRegistrationOptions
import com.yubico.webauthn.data.AuthenticatorSelectionCriteria
import com.yubico.webauthn.data.ByteArray
import com.yubico.webauthn.data.PublicKeyCredential
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor
import com.yubico.webauthn.data.ResidentKeyRequirement
import com.yubico.webauthn.data.RelyingPartyIdentity
import com.yubico.webauthn.data.UserIdentity
import com.yubico.webauthn.data.UserVerificationRequirement
import io.ktor.http.HttpStatusCode
import java.time.Instant
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap

interface PasskeyService {
    fun registrationOptions(accessToken: String?): PasskeyOptionsResult
    fun verifyRegistration(accessToken: String?, request: PasskeyVerificationRequest): PasskeyOperationResult
    fun authenticationOptions(): PasskeyOptionsResult
    fun verifyAuthentication(request: PasskeyVerificationRequest): SessionResult
    fun reset()
}

data class PasskeyOptionsResult(val simulated: Boolean = false, val message: String, val ceremonyId: String, val optionsJson: String)
data class PasskeyVerificationRequest(val ceremonyId: String? = null, val credentialJson: String? = null)
data class PasskeyOperationResult(val simulated: Boolean = false, val message: String, val userId: String)

/** In-memory WebAuthn ceremonies and public credential records; Yubico verifies Android and configured iOS origins. */
class InMemoryPasskeyService(
    private val emailIdentity: EmailIdentityService,
    rpId: String = System.getenv("WEBAUTHN_RP_ID") ?: "passkeys.example.test",
    androidOrigin: String = System.getenv("WEBAUTHN_ANDROID_ORIGIN") ?: "android:apk-key-hash:CONFIGURE_DEBUG_CERTIFICATE_HASH",
    iosOrigin: String? = System.getenv("WEBAUTHN_IOS_ORIGIN"),
    private val clock: Clock = Clock.systemUTC(),
    private val ceremonyTtlSeconds: Long = 180L,
) : PasskeyService {
    private data class Registration(val accountId: String, val request: com.yubico.webauthn.data.PublicKeyCredentialCreationOptions, val expiresAt: Instant)
    private data class Authentication(val request: com.yubico.webauthn.AssertionRequest, val expiresAt: Instant)
    private data class AccountHandle(val accountId: String, val handle: ByteArray)

    private val validRpId = rpId.matches(RP_ID_PATTERN)
    private val configuredRpId = rpId.takeIf { validRpId } ?: DEFAULT_RP_ID
    private val credentials = InMemoryCredentialRepository()
    private val validAndroidOrigin = androidOrigin.matches(ANDROID_ORIGIN_PATTERN)
    private val validIosOrigin = validRpId && iosOrigin == "https://$configuredRpId"
    private val acceptedOrigins = buildSet {
        if (validAndroidOrigin) add(androidOrigin)
        if (validIosOrigin) add(checkNotNull(iosOrigin))
    }
    private val relyingParty = RelyingParty.builder()
        .identity(RelyingPartyIdentity.builder().id(configuredRpId).name("Mobile Identity Lab").build())
        .credentialRepository(credentials)
        .origins(acceptedOrigins.ifEmpty { setOf(androidOrigin) })
        .allowOriginPort(false)
        .allowOriginSubdomain(false)
        .allowUntrustedAttestation(true)
        .validateSignatureCounter(true)
        .build()
    private val configurationReady = validRpId && rpId != DEFAULT_RP_ID && acceptedOrigins.isNotEmpty()
    private val registrations = ConcurrentHashMap<String, Registration>()
    private val authentications = ConcurrentHashMap<String, Authentication>()

    @Synchronized
    override fun registrationOptions(accessToken: String?): PasskeyOptionsResult {
        requireConfiguration()
        expirePendingCeremonies()
        val account = emailIdentity.verifiedAccount(accessToken)
            ?: throw IdentityOperationRequestException("A verified signed-in account is required", HttpStatusCode.Forbidden.value)
        val userHandle = ByteArray(account.userHandle)
        credentials.rememberAccount(account.accountId, userHandle)
        val options = relyingParty.startRegistration(
            StartRegistrationOptions.builder()
                .user(UserIdentity.builder().name(account.accountId).displayName(account.email).id(userHandle).build())
                .authenticatorSelection(
                    AuthenticatorSelectionCriteria.builder()
                        .residentKey(ResidentKeyRequirement.REQUIRED)
                        .userVerification(UserVerificationRequirement.REQUIRED)
                        .build(),
                )
                .build(),
        )
        val id = randomId()
        registrations[id] = Registration(account.accountId, options, Instant.now(clock).plusSeconds(ceremonyTtlSeconds))
        return PasskeyOptionsResult(message = "Passkey creation options generated", ceremonyId = id, optionsJson = options.toCredentialsCreateJson())
    }

    @Synchronized
    override fun verifyRegistration(accessToken: String?, request: PasskeyVerificationRequest): PasskeyOperationResult {
        requireConfiguration()
        val account = emailIdentity.verifiedAccount(accessToken)
            ?: throw IdentityOperationRequestException("A verified signed-in account is required", HttpStatusCode.Forbidden.value)
        val id = request.ceremonyId ?: invalidCeremony()
        val pending = registrations.remove(id) ?: invalidCeremony()
        if (pending.accountId != account.accountId || !pending.expiresAt.isAfter(Instant.now(clock))) invalidCeremony()
        val credentialJson = request.credentialJson ?: invalidCeremony()
        try {
            val response = PublicKeyCredential.parseRegistrationResponseJson(credentialJson)
            val result = relyingParty.finishRegistration(
                FinishRegistrationOptions.builder().request(pending.request).response(response).build(),
            )
            if (!result.isUserVerified) invalidCeremony()
            credentials.add(
                RegisteredCredential.builder()
                    .credentialId(result.keyId.id)
                    .userHandle(ByteArray(account.userHandle))
                    .publicKeyCose(result.publicKeyCose)
                    .signatureCount(result.signatureCount)
                    .build(),
                account.accountId,
            )
            return PasskeyOperationResult(message = "Passkey registered and verified", userId = account.accountId)
        } catch (_: Exception) {
            throw IdentityOperationRequestException("Passkey registration could not be verified", HttpStatusCode.BadRequest.value)
        }
    }

    @Synchronized
    override fun authenticationOptions(): PasskeyOptionsResult {
        requireConfiguration()
        expirePendingCeremonies()
        val request = relyingParty.startAssertion(
            StartAssertionOptions.builder().userVerification(UserVerificationRequirement.REQUIRED).build(),
        )
        val id = randomId()
        authentications[id] = Authentication(request, Instant.now(clock).plusSeconds(ceremonyTtlSeconds))
        return PasskeyOptionsResult(message = "Passkey sign-in options generated", ceremonyId = id, optionsJson = request.toCredentialsGetJson())
    }

    @Synchronized
    override fun verifyAuthentication(request: PasskeyVerificationRequest): SessionResult {
        requireConfiguration()
        val id = request.ceremonyId ?: invalidCeremony()
        val pending = authentications.remove(id) ?: invalidCeremony()
        if (!pending.expiresAt.isAfter(Instant.now(clock))) invalidCeremony()
        val credentialJson = request.credentialJson ?: invalidCeremony()
        try {
            val response = PublicKeyCredential.parseAssertionResponseJson(credentialJson)
            val result = relyingParty.finishAssertion(FinishAssertionOptions.builder().request(pending.request).response(response).build())
            if (!result.isSuccess || !result.isUserVerified) invalidCeremony()
            credentials.updateSignatureCount(result.credential.credentialId, result.signatureCount)
            return emailIdentity.createSessionForVerifiedAccount(result.username)
        } catch (_: IdentityOperationRequestException) {
            throw IdentityOperationRequestException("Passkey sign-in could not be verified", HttpStatusCode.Unauthorized.value)
        } catch (_: Exception) {
            throw IdentityOperationRequestException("Passkey sign-in could not be verified", HttpStatusCode.Unauthorized.value)
        }
    }

    override fun reset() {
        registrations.clear()
        authentications.clear()
        credentials.clear()
    }

    private fun invalidCeremony(): Nothing = throw IdentityOperationRequestException("Passkey ceremony is invalid, expired or already used", HttpStatusCode.BadRequest.value)
    private fun expirePendingCeremonies() {
        val now = Instant.now(clock)
        registrations.entries.removeIf { !it.value.expiresAt.isAfter(now) }
        authentications.entries.removeIf { !it.value.expiresAt.isAfter(now) }
    }
    private fun requireConfiguration() {
        if (!configurationReady) throw IdentityOperationRequestException(
            "Passkey setup is incomplete; configure WEBAUTHN_RP_ID and at least one platform origin",
            HttpStatusCode.ServiceUnavailable.value,
        )
    }

    private class InMemoryCredentialRepository : CredentialRepository {
        private val accounts = ConcurrentHashMap<String, AccountHandle>()
        private val byCredentialId = ConcurrentHashMap<ByteArray, Pair<RegisteredCredential, String>>()
        fun rememberAccount(accountId: String, handle: ByteArray) { accounts[accountId] = AccountHandle(accountId, handle) }
        fun add(credential: RegisteredCredential, accountId: String) {
            byCredentialId[credential.credentialId] = credential to accountId
            accounts[accountId]?.let { accounts[accountId] = it.copy(handle = credential.userHandle) }
        }
        fun updateSignatureCount(id: ByteArray, count: Long) {
            byCredentialId.computeIfPresent(id) { _, value -> value.first.toBuilder().signatureCount(count).build() to value.second }
        }
        fun clear() { accounts.clear(); byCredentialId.clear() }
        override fun getCredentialIdsForUsername(username: String): Set<PublicKeyCredentialDescriptor> =
            byCredentialId.values.filter { it.second == username }.map { PublicKeyCredentialDescriptor.builder().id(it.first.credentialId).build() }.toSet()
        override fun getUserHandleForUsername(username: String): java.util.Optional<ByteArray> =
            java.util.Optional.ofNullable(accounts[username]?.handle)
        override fun getUsernameForUserHandle(userHandle: ByteArray): java.util.Optional<String> =
            java.util.Optional.ofNullable(accounts.values.firstOrNull { it.handle == userHandle }?.accountId)
        override fun lookup(credentialId: ByteArray, userHandle: ByteArray): java.util.Optional<RegisteredCredential> =
            java.util.Optional.ofNullable(byCredentialId[credentialId]?.first?.takeIf { it.userHandle == userHandle })
        override fun lookupAll(credentialId: ByteArray): Set<RegisteredCredential> =
            byCredentialId[credentialId]?.first?.let(::setOf) ?: emptySet()
    }

    private companion object {
        const val DEFAULT_RP_ID = "passkeys.example.test"
        val RP_ID_PATTERN = Regex("^(?=.{1,253}$)(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$")
        val ANDROID_ORIGIN_PATTERN = Regex("^android:apk-key-hash:[A-Za-z0-9_-]{43}$")
        fun randomId() = java.util.UUID.randomUUID().toString()
    }
}
