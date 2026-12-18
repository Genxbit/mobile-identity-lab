package dev.mobileidentitylab.server

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InMemoryPasskeyServiceTest {
    @Test
    fun `registration options require verified session and bind ceremony to its account`() {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val pending = accounts.register(CredentialRequest("one@example.test", PASSWORD))
        val passkeys = service(accounts)
        val notVerified = assertFailsWith<IdentityOperationRequestException> {
            passkeys.registrationOptions(pending.accessToken)
        }
        assertEquals(403, notVerified.statusCode)

        val verified = verifyEmail(accounts, pending)
        val options = passkeys.registrationOptions(verified.accessToken)
        assertFalse(options.simulated)
        assertTrue(options.optionsJson.contains("example.test"))
        assertTrue(options.optionsJson.contains("\"residentKey\":\"required\""))

        val secondAccount = accounts.register(CredentialRequest("two@example.test", PASSWORD))
        verifyEmail(accounts, secondAccount)
        val crossAccount = assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyRegistration(secondAccount.accessToken, PasskeyVerificationRequest(options.ceremonyId, "{}"))
        }
        assertEquals(400, crossAccount.statusCode)
    }

    @Test
    fun `registration ceremony is single use and expires`() {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val account = verifyEmail(accounts, accounts.register(CredentialRequest("one@example.test", PASSWORD)))
        val passkeys = service(accounts)
        val options = passkeys.registrationOptions(account.accessToken)
        val malformed = PasskeyVerificationRequest(options.ceremonyId, "not-json")
        assertFailsWith<IdentityOperationRequestException> { passkeys.verifyRegistration(account.accessToken, malformed) }
        assertFailsWith<IdentityOperationRequestException> { passkeys.verifyRegistration(account.accessToken, malformed) }

        val expiredService = service(accounts, ttl = -1)
        val expired = expiredService.registrationOptions(account.accessToken)
        val failure = assertFailsWith<IdentityOperationRequestException> {
            expiredService.verifyRegistration(account.accessToken, PasskeyVerificationRequest(expired.ceremonyId, "{}"))
        }
        assertEquals(400, failure.statusCode)
    }

    @Test
    fun `discoverable assertion has no account identifier and cannot be replayed`() {
        val passkeys = service(InMemoryEmailIdentityService(exposeVerificationCode = true))
        val options = passkeys.authenticationOptions()
        assertFalse(options.simulated)
        assertTrue(options.optionsJson.contains("example.test"))

        val invalidCredential = PasskeyVerificationRequest(options.ceremonyId, "not-json")
        val invalid = assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyAuthentication(invalidCredential)
        }
        assertEquals(401, invalid.statusCode)
        assertFailsWith<IdentityOperationRequestException> { passkeys.verifyAuthentication(invalidCredential) }
    }

    @Test
    fun `real generated credential is verified and assertion creates an authenticated session`() {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val account = verifyEmail(accounts, accounts.register(CredentialRequest("one@example.test", PASSWORD)))
        val passkeys = service(accounts)
        val registration = passkeys.registrationOptions(account.accessToken)
        val authenticator = SyntheticPasskeyClient.fromRegistrationOptions(registration.optionsJson)
        val origin = "android:apk-key-hash:${"A".repeat(43)}"
        passkeys.verifyRegistration(
            account.accessToken,
            PasskeyVerificationRequest(
                registration.ceremonyId,
                authenticator.registrationResponse(registration.optionsJson, "example.test", origin),
            ),
        )

        val change = accounts.requestEmailChange(account.accessToken, EmailChangeRequest("changed@example.test"))
        accounts.confirmEmailChange(account.accessToken, EmailVerificationRequest(change.demoCode))
        accounts.register(CredentialRequest("one@example.test", PASSWORD))
        val authentication = passkeys.authenticationOptions()
        val session = passkeys.verifyAuthentication(
            PasskeyVerificationRequest(
                authentication.ceremonyId,
                authenticator.assertionResponse(authentication.optionsJson, "example.test", origin),
            ),
        )
        assertTrue(session.authenticated)
        assertEquals(account.accountId, session.accountId)
        assertEquals("changed@example.test", session.email)
        assertTrue(accounts.profile(session.accessToken).profile.containsKey("email"))
    }

    @Test
    fun `configured iOS web origin is accepted while an unconfigured origin is rejected`() {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val account = verifyEmail(accounts, accounts.register(CredentialRequest("one@example.test", PASSWORD)))
        val iosOrigin = "https://example.test"
        val passkeys = InMemoryPasskeyService(
            emailIdentity = accounts,
            rpId = "example.test",
            androidOrigin = "android:apk-key-hash:${"A".repeat(43)}",
            iosOrigin = iosOrigin,
        )
        val registration = passkeys.registrationOptions(account.accessToken)
        val authenticator = SyntheticPasskeyClient.fromRegistrationOptions(registration.optionsJson)
        passkeys.verifyRegistration(
            account.accessToken,
            PasskeyVerificationRequest(
                registration.ceremonyId,
                authenticator.registrationResponse(registration.optionsJson, "example.test", iosOrigin),
            ),
        )
        val authentication = passkeys.authenticationOptions()
        val session = passkeys.verifyAuthentication(
            PasskeyVerificationRequest(
                authentication.ceremonyId,
                authenticator.assertionResponse(authentication.optionsJson, "example.test", iosOrigin),
            ),
        )
        assertTrue(session.authenticated)

        val androidOnly = service(accounts)
        val rejectedRegistration = androidOnly.registrationOptions(account.accessToken)
        val rejectedAuthenticator = SyntheticPasskeyClient.fromRegistrationOptions(rejectedRegistration.optionsJson)
        val rejected = assertFailsWith<IdentityOperationRequestException> {
            androidOnly.verifyRegistration(
                account.accessToken,
                PasskeyVerificationRequest(
                    rejectedRegistration.ceremonyId,
                    rejectedAuthenticator.registrationResponse(rejectedRegistration.optionsJson, "example.test", iosOrigin),
                ),
            )
        }
        assertEquals(400, rejected.statusCode)
    }

    @Test
    fun `verifier rejects mismatched origin relying party and assertion signature`() {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val account = verifyEmail(accounts, accounts.register(CredentialRequest("one@example.test", PASSWORD)))
        val passkeys = service(accounts)
        val origin = "android:apk-key-hash:${"A".repeat(43)}"

        val wrongOrigin = passkeys.registrationOptions(account.accessToken)
        val originProof = SyntheticPasskeyClient.fromRegistrationOptions(wrongOrigin.optionsJson)
            .registrationResponse(wrongOrigin.optionsJson, "example.test", "android:apk-key-hash:${"B".repeat(43)}")
        assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyRegistration(account.accessToken, PasskeyVerificationRequest(wrongOrigin.ceremonyId, originProof))
        }

        val wrongChallenge = passkeys.registrationOptions(account.accessToken)
        val challengeProof = SyntheticPasskeyClient.fromRegistrationOptions(wrongChallenge.optionsJson)
            .registrationResponse(wrongChallenge.optionsJson, "example.test", origin, challengeOverride = "not-the-issued-challenge")
        assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyRegistration(account.accessToken, PasskeyVerificationRequest(wrongChallenge.ceremonyId, challengeProof))
        }

        val wrongRp = passkeys.registrationOptions(account.accessToken)
        val rpProof = SyntheticPasskeyClient.fromRegistrationOptions(wrongRp.optionsJson)
            .registrationResponse(wrongRp.optionsJson, "other.test", origin)
        assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyRegistration(account.accessToken, PasskeyVerificationRequest(wrongRp.ceremonyId, rpProof))
        }

        val registration = passkeys.registrationOptions(account.accessToken)
        val authenticator = SyntheticPasskeyClient.fromRegistrationOptions(registration.optionsJson)
        passkeys.verifyRegistration(
            account.accessToken,
            PasskeyVerificationRequest(registration.ceremonyId, authenticator.registrationResponse(registration.optionsJson, "example.test", origin)),
        )
        val authentication = passkeys.authenticationOptions()
        val tampered = authenticator.assertionResponse(authentication.optionsJson, "example.test", origin, tamperSignature = true)
        val rejected = assertFailsWith<IdentityOperationRequestException> {
            passkeys.verifyAuthentication(PasskeyVerificationRequest(authentication.ceremonyId, tampered))
        }
        assertEquals(401, rejected.statusCode)
    }

    @Test
    fun `passkey ceremony refuses missing Android origin configuration`() {
        val account = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val service = InMemoryPasskeyService(account, rpId = "example.test", androidOrigin = "")
        val failure = assertFailsWith<IdentityOperationRequestException> { service.authenticationOptions() }
        assertEquals(503, failure.statusCode)
    }

    private fun service(accounts: EmailIdentityService, ttl: Long = 180) = InMemoryPasskeyService(
        emailIdentity = accounts,
        rpId = "example.test",
        androidOrigin = "android:apk-key-hash:${"A".repeat(43)}",
        clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC),
        ceremonyTtlSeconds = ttl,
    )

    private fun verifyEmail(accounts: EmailIdentityService, registered: SessionResult): SessionResult {
        accounts.verifyEmail(registered.accessToken, EmailVerificationRequest(registered.demoCode))
        return registered
    }

    private companion object {
        const val PASSWORD = "correct horse battery staple"
    }
}
