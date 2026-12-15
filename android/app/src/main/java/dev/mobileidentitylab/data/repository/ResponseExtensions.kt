package dev.mobileidentitylab.data.repository

import com.google.gson.Gson
import java.io.IOException
import retrofit2.Response

internal class ApiResponseException(message: String, val statusCode: Int) : IOException(message)

private data class ApiErrorResponse(val message: String? = null)

internal fun <T : Any> Response<T>.requireBody(): T {
    if (!isSuccessful) {
        val apiMessage = runCatching {
            errorBody()?.string()?.let { Gson().fromJson(it, ApiErrorResponse::class.java)?.message }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        throw ApiResponseException(apiMessage ?: "The server returned HTTP ${code()}.", code())
    }
    return body() ?: throw IOException("Identity lab returned an empty response")
}
