package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Retrofit contract mirroring the ASP.NET Core Web API endpoints specified in the
 * TIMEBOUND architecture (Cities, VehicleTypes, GoodsTypes, Auth, Driver Registration,
 * Document Upload, and Admin Approval). Currently the mobile app runs against the local
 * relational Room database so all workflows operate end-to-end offline.
 */
interface TimeboundApiService {

    @GET("api/v1/cities/active")
    suspend fun getActiveCities(): ApiResponse<List<CityDto>>

    @GET("api/v1/vehicle-types/active")
    suspend fun getActiveVehicleTypes(): ApiResponse<List<VehicleTypeDto>>

    @GET("api/v1/goods-types/active")
    suspend fun getActiveGoodsTypes(): ApiResponse<List<GoodsTypeDto>>

    @POST("api/v1/auth/otp/verify")
    suspend fun verifyOtp(@Body request: OtpVerifyRequest): ApiResponse<AuthTokenResponse>

    @POST("api/v1/drivers/applications")
    suspend fun submitDriverApplication(@Body payload: DriverApplicationSubmitDto): ApiResponse<DriverStatusDto>

    @GET("api/v1/drivers/applications/{refId}/status")
    suspend fun getDriverStatus(@Path("refId") refId: String): ApiResponse<DriverStatusDto>

    @PUT("api/v1/admin/drivers/{appId}/status")
    suspend fun updateApplicationStatus(
        @Path("appId") appId: Long,
        @Body request: AdminStatusChangeRequest
    ): ApiResponse<DriverStatusDto>
}

data class ApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T?
)

data class CityDto(val id: Long, val name: String, val state: String, val isActive: Boolean)
data class VehicleTypeDto(
    val id: Long,
    val name: String,
    val weightCapacityTons: Double,
    val minimumFare: Double,
    val perKmRate: Double,
    val additionalCharges: Double,
    val isActive: Boolean
)
data class GoodsTypeDto(
    val id: Long,
    val name: String,
    val isRestricted: Boolean,
    val handlingInstructions: String
)
data class OtpVerifyRequest(val mobileNumber: String, val otp: String)
data class AuthTokenResponse(val accessToken: String, val refreshToken: String, val role: String)
data class DriverApplicationSubmitDto(
    val ownerName: String,
    val vehicleNumber: String,
    val cityId: Long,
    val vehicleTypeId: Long,
    val isSelfDriving: Boolean,
    val driverName: String,
    val driverMobile: String
)
data class DriverStatusDto(val referenceId: String, val status: String, val remarks: String?)
data class AdminStatusChangeRequest(val newStatus: String, val remarks: String)
