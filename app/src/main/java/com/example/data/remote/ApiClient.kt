package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

sealed interface ApiCallResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiCallResult<T>
    data class AuthError(val httpCode: Int, val message: String) : ApiCallResult<Nothing>
    data class EndpointNotConfigured(val httpCode: Int, val message: String) : ApiCallResult<Nothing>
    data class ServerError(val httpCode: Int?, val message: String) : ApiCallResult<Nothing>
    data class NetworkError(val message: String) : ApiCallResult<Nothing>
}

class ApiClient(
    private val moshi: Moshi = defaultMoshi()
) {
    fun createService(
        normalizedBaseUrl: String,
        apiKeyProvider: () -> String?,
        deviceNameProvider: () -> String?
    ): AsifsMethodApiService {
        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("Accept", "application/json")
                .header(ApiEndpointConfig.HEADER_CLIENT_PLATFORM, "android")

            val key = apiKeyProvider()?.trim()
            if (!key.isNullOrEmpty()) {
                builder.header(ApiEndpointConfig.HEADER_DEVICE_API_KEY, key)
                builder.header(
                    ApiEndpointConfig.HEADER_AUTHORIZATION,
                    "${ApiEndpointConfig.AUTHORIZATION_SCHEME_BEARER} $key"
                )
            }
            val deviceName = deviceNameProvider()?.trim()
            if (!deviceName.isNullOrEmpty()) {
                builder.header(ApiEndpointConfig.HEADER_DEVICE_NAME, deviceName)
            }
            chain.proceed(builder.build())
        }

        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader(ApiEndpointConfig.HEADER_AUTHORIZATION)
            redactHeader(ApiEndpointConfig.HEADER_DEVICE_API_KEY)
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()

        return Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AsifsMethodApiService::class.java)
    }

    fun resolveEndpointUrl(normalizedBaseUrl: String, relativePath: String): String {
        val cleanBase = normalizedBaseUrl.trimEnd('/')
        val cleanPath = relativePath.trimStart('/')
        return "$cleanBase/$cleanPath"
    }

    suspend fun <T> safeExecute(block: suspend () -> Response<ApiResponse<T>>): ApiCallResult<T> {
        return try {
            val response = block()
            val code = response.code()
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null) {
                    ApiCallResult.ServerError(code, "Server returned an empty response body.")
                } else if (!body.success || body.data == null) {
                    val msg = body.message ?: "Server did not confirm request success."
                    if (code == 401 || code == 403 || body.errorCode?.contains("AUTH", ignoreCase = true) == true) {
                        ApiCallResult.AuthError(code, msg)
                    } else {
                        ApiCallResult.ServerError(code, msg)
                    }
                } else {
                    ApiCallResult.Success(body.data, body.message)
                }
            } else {
                val errorSnippet = parseErrorMessage(response)
                when (code) {
                    401, 403 -> ApiCallResult.AuthError(
                        code,
                        errorSnippet ?: "Authentication rejected by server (HTTP $code). Verify your Device API Key."
                    )
                    404 -> ApiCallResult.EndpointNotConfigured(
                        code,
                        errorSnippet ?: "API endpoint returned HTTP 404. Ensure the ASIF'S METHOD website API endpoints match ApiEndpointConfig."
                    )
                    in 400..499 -> ApiCallResult.ServerError(
                        code,
                        errorSnippet ?: "Client request rejected by server (HTTP $code)."
                    )
                    else -> ApiCallResult.ServerError(
                        code,
                        errorSnippet ?: "Server error (HTTP $code). Will retry automatically."
                    )
                }
            }
        } catch (e: SSLException) {
            ApiCallResult.NetworkError("TLS/SSL verification failed: ${e.localizedMessage ?: "Untrusted certificate"}")
        } catch (e: IOException) {
            ApiCallResult.NetworkError("Network unavailable or server unreachable: ${e.localizedMessage ?: "Timeout"}")
        } catch (e: Exception) {
            ApiCallResult.ServerError(null, "Unexpected response format: ${e.localizedMessage ?: "Invalid JSON"}")
        }
    }

    private fun <T> parseErrorMessage(response: Response<ApiResponse<T>>): String? {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()?.take(512) ?: return null
        return runCatching {
            val adapter = moshi.adapter(ApiResponse::class.java)
            adapter.fromJson(raw)?.message
        }.getOrNull()
    }

    companion object {
        fun defaultMoshi(): Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
}

private val ApiEndpointConfig.AUTHORIZATION_SCHEME_BEARER: String
    get() = "Bearer"
