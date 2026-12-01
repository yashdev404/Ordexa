package com.example.ordexa.data.remote.dto

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

// --- Auth DTOs ---
data class LoginRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class LoginResponseDto(
    @SerializedName("token") val token: String,
    @SerializedName("tokenType") val tokenType: String,
    @SerializedName("userId") val userId: String,
    @SerializedName("name") val name: String,
    @SerializedName("email") val email: String,
    @SerializedName("role") val role: String,
    @SerializedName("companyId") val companyId: String,
    @SerializedName("permittedFactoryIds") val permittedFactoryIds: List<String>? = emptyList()
)

// --- Order DTOs ---
data class OrderItemDto(
    @SerializedName("productId") val productId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("description") val description: String,
    @SerializedName("uom") val uom: String = "PCS",
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("unitPrice") val unitPrice: BigDecimal
)

data class OrderIngestRequestDto(
    @SerializedName("companyId") val companyId: String,
    @SerializedName("factoryId") val factoryId: String,
    @SerializedName("customerId") val customerId: String,
    @SerializedName("externalPoNumber") val externalPoNumber: String,
    @SerializedName("orderDate") val orderDate: String,
    @SerializedName("requestedDeliveryDate") val requestedDeliveryDate: String?,
    @SerializedName("priority") val priority: String = "Normal",
    @SerializedName("supplierName") val supplierName: String,
    @SerializedName("shipToAddress") val shipToAddress: String,
    @SerializedName("billToAddress") val billToAddress: String,
    @SerializedName("deliveryInstructions") val deliveryInstructions: String?,
    @SerializedName("lineItems") val lineItems: List<OrderItemDto>
)

data class RemoteOrderEntityDto(
    @SerializedName("id") val id: String,
    @SerializedName("companyId") val companyId: String,
    @SerializedName("factoryId") val factoryId: String,
    @SerializedName("customerId") val customerId: String,
    @SerializedName("externalPoNumber") val externalPoNumber: String,
    @SerializedName("orderDate") val orderDate: String,
    @SerializedName("requestedDeliveryDate") val requestedDeliveryDate: String?,
    @SerializedName("priority") val priority: String,
    @SerializedName("status") val status: String,
    @SerializedName("supplierName") val supplierName: String?,
    @SerializedName("shipToAddress") val shipToAddress: String?,
    @SerializedName("billToAddress") val billToAddress: String?,
    @SerializedName("subtotal") val subtotal: BigDecimal,
    @SerializedName("gstAmount") val gstAmount: BigDecimal,
    @SerializedName("totalAmount") val totalAmount: BigDecimal,
    @SerializedName("deliveryInstructions") val deliveryInstructions: String?,
    @SerializedName("lineItems") val lineItems: List<RemoteOrderItemEntityDto>? = emptyList()
)

data class RemoteOrderItemEntityDto(
    @SerializedName("id") val id: String,
    @SerializedName("productId") val productId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("description") val description: String?,
    @SerializedName("uom") val uom: String,
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("unitPrice") val unitPrice: BigDecimal,
    @SerializedName("totalAmount") val totalAmount: BigDecimal
)

// --- Inventory DTOs ---
data class RemoteStockDto(
    @SerializedName("id") val id: String,
    @SerializedName("warehouseId") val warehouseId: String,
    @SerializedName("productId") val productId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("physicalQty") val physicalQty: Int,
    @SerializedName("reservedQty") val reservedQty: Int,
    @SerializedName("version") val version: Long
)

data class GrnReceiptRequestDto(
    @SerializedName("warehouseId") val warehouseId: String,
    @SerializedName("productId") val productId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("grnReference") val grnReference: String,
    @SerializedName("performedBy") val performedBy: String,
    @SerializedName("approvedBy") val approvedBy: String
)

data class DamageReportRequestDto(
    @SerializedName("warehouseId") val warehouseId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("quantity") val quantity: Int,
    @SerializedName("damageReference") val damageReference: String,
    @SerializedName("performedBy") val performedBy: String,
    @SerializedName("approvedBy") val approvedBy: String,
    @SerializedName("notes") val notes: String?
)

// --- Dispatch DTOs ---
data class RemoteTruckDto(
    @SerializedName("id") val id: String,
    @SerializedName("factoryId") val factoryId: String,
    @SerializedName("vehicleNumber") val vehicleNumber: String,
    @SerializedName("driverName") val driverName: String,
    @SerializedName("driverPhone") val driverPhone: String?,
    @SerializedName("capacityWeightKg") val capacityWeightKg: BigDecimal?,
    @SerializedName("routeName") val routeName: String,
    @SerializedName("status") val status: String
)

data class RemoteShipmentDto(
    @SerializedName("id") val id: String,
    @SerializedName("factoryId") val factoryId: String,
    @SerializedName("truckId") val truckId: String?,
    @SerializedName("shipmentNumber") val shipmentNumber: String,
    @SerializedName("destinationCity") val destinationCity: String,
    @SerializedName("status") val status: String,
    @SerializedName("totalUnits") val totalUnits: Int,
    @SerializedName("loadedUnits") val loadedUnits: Int,
    @SerializedName("createdBy") val createdBy: String,
    @SerializedName("approvedBy") val approvedBy: String?
)

data class TruckAssignRequestDto(
    @SerializedName("shipmentId") val shipmentId: String,
    @SerializedName("truckId") val truckId: String
)

// --- AI Assistant DTOs ---
data class AiQueryRequestDto(
    @SerializedName("query") val query: String,
    @SerializedName("factoryId") val factoryId: String? = "00000000-0000-0000-0000-000000000010",
    @SerializedName("warehouseId") val warehouseId: String? = "00000000-0000-0000-0000-000000000100"
)

data class AiQueryResponseDto(
    @SerializedName("answer") val answer: String,
    @SerializedName("modelUsed") val modelUsed: String,
    @SerializedName("geminiPowered") val geminiPowered: Boolean
)

data class BarcodeVerifyRequestDto(
    @SerializedName("shipmentId") val shipmentId: String,
    @SerializedName("scannedSku") val scannedSku: String
)

data class BarcodeVerifyResponseDto(
    @SerializedName("matched") val matched: Boolean,
    @SerializedName("scannedSku") val scannedSku: String,
    @SerializedName("shipmentId") val shipmentId: String,
    @SerializedName("shipmentNumber") val shipmentNumber: String,
    @SerializedName("shipmentStatus") val shipmentStatus: String,
    @SerializedName("message") val message: String,
    @SerializedName("discrepancyId") val discrepancyId: String?
)

// --- Product / SKU DTOs ---
data class RemoteProductDto(
    @SerializedName("id") val id: String,
    @SerializedName("companyId") val companyId: String,
    @SerializedName("sku") val sku: String,
    @SerializedName("name") val name: String,
    @SerializedName("uom") val uom: String,
    @SerializedName("unitPrice") val unitPrice: BigDecimal
)

data class CreateProductRequestDto(
    @SerializedName("companyId") val companyId: String = "00000000-0000-0000-0000-000000000001",
    @SerializedName("sku") val sku: String,
    @SerializedName("name") val name: String,
    @SerializedName("uom") val uom: String = "PCS",
    @SerializedName("unitPrice") val unitPrice: BigDecimal
)

// --- Discrepancy DTOs ---
data class RemoteDiscrepancyDto(
    @SerializedName("id") val id: String,
    @SerializedName("shipmentId") val shipmentId: String?,
    @SerializedName("orderId") val orderId: String?,
    @SerializedName("discrepancyType") val discrepancyType: String,
    @SerializedName("expectedValue") val expectedValue: String,
    @SerializedName("observedValue") val observedValue: String,
    @SerializedName("detectedAtStage") val detectedAtStage: String,
    @SerializedName("resolutionStatus") val resolutionStatus: String,
    @SerializedName("exceptionReason") val exceptionReason: String?,
    @SerializedName("approvedBy") val approvedBy: String?
)
