package dev.mobileidentitylab.data.repository

import java.io.IOException

internal fun <T : Any> retrofit2.Response<T>.requireBody(): T {
    if (!isSuccessful) throw IOException("Identity lab request failed with HTTP ${code()}")
    return body() ?: throw IOException("Identity lab returned an empty response")
}
