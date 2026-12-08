package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

interface VpnGateApi {
    @GET("api/iphone/")
    suspend fun fetchVpnGateCsv(): ResponseBody

    @GET
    suspend fun fetchPublicIp(@Url url: String): PublicIpResponse
}

@JsonClass(generateAdapter = true)
data class PublicIpResponse(
    @Json(name = "ip") val ip: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "country_code") val countryCode: String? = null,
    @Json(name = "connection") val connection: ConnectionInfo? = null
)

@JsonClass(generateAdapter = true)
data class ConnectionInfo(
    @Json(name = "isp") val isp: String? = null
)
