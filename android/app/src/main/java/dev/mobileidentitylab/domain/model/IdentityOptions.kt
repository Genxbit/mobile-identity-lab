package dev.mobileidentitylab.domain.model

enum class AuthenticationMethod { EMAIL_PASSWORD, PASSKEY, GOOGLE, FACEBOOK, OIDC_PKCE }
enum class TokenStorageMode { IN_MEMORY, DATASTORE, KEYSTORE_ENCRYPTED_DATASTORE }
enum class RefreshStrategy { MANUAL, REACTIVE, PROACTIVE }
