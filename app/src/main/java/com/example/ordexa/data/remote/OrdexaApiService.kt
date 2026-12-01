package com.example.ordexa.data.remote

import com.example.ordexa.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.*

interface OrdexaApiService {

    // --- Authentication ---
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): Response<LoginResponseDto>

    // --- Orders ---
    @GET("orders")
    suspend fun getOrders(@Query("factoryId") factoryId: String): Response<List<RemoteOrderEntityDto>>

    @POST("orders/ingest")
    suspend fun ingestOrder(@Body request: OrderIngestRequestDto): Response<RemoteOrderEntityDto>

    @PUT("orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") id: String,
        @Query("status") status: String
    ): Response<RemoteOrderEntityDto>

    // --- Inventory ---
    @GET("inventory/stock")
    suspend fun getStock(@Query("warehouseId") warehouseId: String): Response<List<RemoteStockDto>>

    @POST("inventory/grn")
    suspend fun recordGrn(@Body request: GrnReceiptRequestDto): Response<RemoteStockDto>

    @POST("inventory/damage")
    suspend fun recordDamage(@Body request: DamageReportRequestDto): Response<RemoteStockDto>

    // --- Dispatch & Logistics ---
    @GET("dispatch/shipments")
    suspend fun getShipments(@Query("factoryId") factoryId: String): Response<List<RemoteShipmentDto>>

    @GET("dispatch/trucks")
    suspend fun getTrucks(@Query("factoryId") factoryId: String): Response<List<RemoteTruckDto>>

    @POST("dispatch/assign-truck")
    suspend fun assignTruck(@Body request: TruckAssignRequestDto): Response<RemoteShipmentDto>

    @POST("dispatch/shipments/{id}/approve")
    suspend fun approveDispatch(
        @Path("id") shipmentId: String,
        @Query("approvedBy") approvedBy: String?
    ): Response<RemoteShipmentDto>

    @POST("dispatch/verify-barcode")
    suspend fun verifyBarcode(@Body request: BarcodeVerifyRequestDto): Response<BarcodeVerifyResponseDto>

    @GET("dispatch/discrepancies")
    suspend fun getDiscrepancies(@Query("status") status: String? = null): Response<List<RemoteDiscrepancyDto>>

    @POST("dispatch/resolve-discrepancy/{id}")
    suspend fun resolveDiscrepancy(
        @Path("id") discrepancyId: String,
        @Query("approvedBy") approvedBy: String? = "00000000-0000-0000-0000-000000001000",
        @Query("reason") reason: String
    ): Response<RemoteDiscrepancyDto>

    // --- Products / SKU Catalog ---
    @GET("products")
    suspend fun getProducts(@Query("companyId") companyId: String): Response<List<RemoteProductDto>>

    @POST("products")
    suspend fun createProduct(@Body request: CreateProductRequestDto): Response<RemoteProductDto>

    // --- EOD Summary ---
    @GET("eod/summary")
    suspend fun getEodSummary(
        @Query("factoryId") factoryId: String,
        @Query("date") date: String?
    ): Response<Map<String, Any>>

    // --- AI Assistant (Gemini) ---
    @POST("ai/query")
    suspend fun queryAi(@Body request: AiQueryRequestDto): Response<AiQueryResponseDto>
}
