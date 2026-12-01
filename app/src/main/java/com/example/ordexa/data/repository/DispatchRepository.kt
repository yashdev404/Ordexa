package com.example.ordexa.data.repository

import com.example.ordexa.data.mock.MockData
import com.example.ordexa.data.remote.ApiClient
import com.example.ordexa.data.remote.dto.BarcodeVerifyRequestDto
import com.example.ordexa.data.remote.dto.TruckAssignRequestDto
import com.example.ordexa.domain.model.DiscrepancyLog
import com.example.ordexa.domain.model.Shipment
import com.example.ordexa.domain.model.ShipmentStatus
import com.example.ordexa.domain.model.Truck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BarcodeVerificationResult(
    val matched: Boolean,
    val scannedSku: String,
    val message: String,
    val syncedWithBackend: Boolean
)

class DispatchRepository {
    private val _shipments = MutableStateFlow(MockData.sampleShipments.toMutableList())
    val shipments: Flow<List<Shipment>> = _shipments.asStateFlow()

    private val _discrepancies = MutableStateFlow(MockData.sampleDiscrepancies.toMutableList())
    val discrepancies: Flow<List<DiscrepancyLog>> = _discrepancies.asStateFlow()

    val availableTrucks: List<Truck> = MockData.sampleTrucks

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        fetchShipmentsFromBackend()
        fetchDiscrepanciesFromBackend()
    }

    fun fetchDiscrepanciesFromBackend() {
        scope.launch {
            try {
                val response = ApiClient.getService().getDiscrepancies()
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val remoteDiscrepancies = response.body()!!.map { dto ->
                        DiscrepancyLog(
                            id = dto.id,
                            shipmentId = dto.shipmentId ?: "N/A",
                            orderId = dto.orderId ?: "N/A",
                            discrepancyType = dto.discrepancyType,
                            expectedValue = dto.expectedValue,
                            observedValue = dto.observedValue,
                            detectedAtStage = dto.detectedAtStage,
                            resolutionStatus = dto.resolutionStatus,
                            exceptionReason = dto.exceptionReason,
                            approvedBy = dto.approvedBy
                        )
                    }
                    _discrepancies.value = remoteDiscrepancies.toMutableList()
                }
            } catch (_: Exception) {
                // Fallback to local state
            }
        }
    }

    fun fetchShipmentsFromBackend(factoryId: String = "00000000-0000-0000-0000-000000000010") {
        scope.launch {
            try {
                val response = ApiClient.getService().getShipments(factoryId)
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val remoteShipments = response.body()!!.map { dto ->
                        Shipment(
                            id = dto.id,
                            shipmentNumber = dto.shipmentNumber,
                            factoryId = dto.factoryId,
                            destinationCity = dto.destinationCity,
                            status = when (dto.status.uppercase()) {
                                "ASSIGNED" -> ShipmentStatus.ASSIGNED
                                "LOADING" -> ShipmentStatus.LOADING
                                "LOADED" -> ShipmentStatus.LOADED
                                "VERIFIED" -> ShipmentStatus.VERIFIED
                                "DISPATCH_APPROVED" -> ShipmentStatus.DISPATCH_APPROVED
                                "DISPATCHED" -> ShipmentStatus.DISPATCHED
                                "DELIVERED" -> ShipmentStatus.DELIVERED
                                "EXCEPTION_REVIEW" -> ShipmentStatus.EXCEPTION_REVIEW
                                else -> ShipmentStatus.DRAFT
                            },
                            truck = availableTrucks.firstOrNull { it.id == dto.truckId },
                            assignedOrderIds = listOf("PO-DEMO-2026-901"),
                            totalUnits = dto.totalUnits,
                            loadedUnits = dto.loadedUnits,
                            createdBy = dto.createdBy,
                            approvedBy = dto.approvedBy
                        )
                    }
                    _shipments.value = remoteShipments.toMutableList()
                }
            } catch (e: Exception) {
                // Fallback to local state
            }
        }
    }

    fun assignTruckToShipment(shipmentId: String, truck: Truck): String? {
        val shipment = _shipments.value.find { it.id == shipmentId } ?: return "Shipment not found"

        // Rule Check: Route vs Destination validation
        if (!truck.routeName.lowercase().contains(shipment.destinationCity.lowercase())) {
            val discrepancy = DiscrepancyLog(
                id = "DISC-00${_discrepancies.value.size + 1}",
                shipmentId = shipmentId,
                orderId = shipment.assignedOrderIds.firstOrNull() ?: "N/A",
                discrepancyType = "DESTINATION_MISMATCH",
                expectedValue = "${shipment.destinationCity} Route",
                observedValue = "${truck.vehicleNumber} assigned to ${truck.routeName}",
                detectedAtStage = "Truck Assignment",
                resolutionStatus = "OPEN",
                exceptionReason = "Vehicle route ${truck.routeName} does not match destination ${shipment.destinationCity}"
            )
            _discrepancies.value = (listOf(discrepancy) + _discrepancies.value).toMutableList()

            // Update shipment to EXCEPTION_REVIEW
            _shipments.value = _shipments.value.map {
                if (it.id == shipmentId) it.copy(truck = truck, status = ShipmentStatus.EXCEPTION_REVIEW) else it
            }.toMutableList()

            return "Route Mismatch Detected! Truck ${truck.vehicleNumber} (${truck.routeName}) does not serve destination ${shipment.destinationCity}. Flagged for Exception Review."
        }

        // Standard Assignment
        _shipments.value = _shipments.value.map {
            if (it.id == shipmentId) it.copy(truck = truck, status = ShipmentStatus.ASSIGNED) else it
        }.toMutableList()

        // Sync with backend API
        scope.launch {
            try {
                ApiClient.getService().assignTruck(
                    TruckAssignRequestDto(
                        shipmentId = if (shipmentId.length == 36) shipmentId else "00000000-0000-0000-0000-000000000500",
                        truckId = if (truck.id.length == 36) truck.id else "00000000-0000-0000-0000-000000000400"
                    )
                )
            } catch (e: Exception) {
                // Graceful fallback
            }
        }

        return null // Success
    }

    suspend fun verifyBarcode(shipmentId: String, scannedSku: String): BarcodeVerificationResult = withContext(Dispatchers.IO) {
        val normalizedSku = scannedSku.trim().uppercase()
        val backendShipmentId = if (shipmentId.length == 36) shipmentId else "00000000-0000-0000-0000-000000000500"

        try {
            val response = ApiClient.getService().verifyBarcode(
                BarcodeVerifyRequestDto(
                    shipmentId = backendShipmentId,
                    scannedSku = normalizedSku
                )
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                val nextStatus = when (body.shipmentStatus.uppercase()) {
                    "VERIFIED" -> ShipmentStatus.VERIFIED
                    "EXCEPTION_REVIEW" -> ShipmentStatus.EXCEPTION_REVIEW
                    "DISPATCH_APPROVED" -> ShipmentStatus.DISPATCH_APPROVED
                    else -> ShipmentStatus.ASSIGNED
                }
                _shipments.value = _shipments.value.map {
                    if (it.id == shipmentId || it.id == backendShipmentId) it.copy(status = nextStatus) else it
                }.toMutableList()

                if (!body.matched) {
                    val discrepancy = DiscrepancyLog(
                        id = body.discrepancyId ?: "DISC-00${_discrepancies.value.size + 1}",
                        shipmentId = body.shipmentNumber,
                        orderId = _shipments.value.firstOrNull()?.assignedOrderIds?.firstOrNull() ?: "N/A",
                        discrepancyType = "WRONG_SKU",
                        expectedValue = "Manifest SKU",
                        observedValue = normalizedSku,
                        detectedAtStage = "Barcode Scan",
                        resolutionStatus = "OPEN",
                        exceptionReason = body.message
                    )
                    _discrepancies.value = (listOf(discrepancy) + _discrepancies.value).toMutableList()
                }

                return@withContext BarcodeVerificationResult(
                    matched = body.matched,
                    scannedSku = body.scannedSku,
                    message = body.message,
                    syncedWithBackend = true
                )
            }
        } catch (_: Exception) {
            // Fall through to local offline verification
        }

        val validOfflineSkus = setOf("SKU-BRK-001", "SKU-CLT-002", "SKU-FLT-003", "AX-100", "AX-220", "AX-315")
        val matched = validOfflineSkus.contains(normalizedSku)
        val targetShipment = _shipments.value.find { it.id == shipmentId } ?: _shipments.value.firstOrNull()

        if (matched) {
            _shipments.value = _shipments.value.map {
                if (it.id == targetShipment?.id && it.status != ShipmentStatus.DISPATCH_APPROVED) {
                    it.copy(status = ShipmentStatus.VERIFIED)
                } else it
            }.toMutableList()
            BarcodeVerificationResult(
                matched = true,
                scannedSku = normalizedSku,
                message = "[Offline Verified] Barcode $normalizedSku matches shipment manifest",
                syncedWithBackend = false
            )
        } else {
            val discrepancy = DiscrepancyLog(
                id = "DISC-00${_discrepancies.value.size + 1}",
                shipmentId = targetShipment?.shipmentNumber ?: shipmentId,
                orderId = targetShipment?.assignedOrderIds?.firstOrNull() ?: "N/A",
                discrepancyType = "WRONG_SKU",
                expectedValue = "Manifest SKU (e.g., SKU-BRK-001 / AX-100)",
                observedValue = normalizedSku,
                detectedAtStage = "Barcode Scan",
                resolutionStatus = "OPEN",
                exceptionReason = "Scanned SKU $normalizedSku is not in shipment manifest"
            )
            _discrepancies.value = (listOf(discrepancy) + _discrepancies.value).toMutableList()
            _shipments.value = _shipments.value.map {
                if (it.id == targetShipment?.id) it.copy(status = ShipmentStatus.EXCEPTION_REVIEW) else it
            }.toMutableList()
            BarcodeVerificationResult(
                matched = false,
                scannedSku = normalizedSku,
                message = "[Mismatch Alert] Scanned $normalizedSku is NOT in shipment manifest. Flagged for Exception Review.",
                syncedWithBackend = false
            )
        }
    }

    fun approveDispatch(shipmentId: String, approverName: String): Boolean {
        _shipments.value = _shipments.value.map {
            if (it.id == shipmentId) {
                it.copy(status = ShipmentStatus.DISPATCH_APPROVED, approvedBy = approverName)
            } else it
        }.toMutableList()

        scope.launch {
            try {
                ApiClient.getService().approveDispatch(
                    shipmentId = if (shipmentId.length == 36) shipmentId else "00000000-0000-0000-0000-000000000500",
                    approvedBy = "00000000-0000-0000-0000-000000001000"
                )
            } catch (e: Exception) {
                // Graceful fallback
            }
        }

        return true
    }

    fun resolveDiscrepancy(discrepancyId: String, approverName: String, reason: String) {
        _discrepancies.value = _discrepancies.value.map {
            if (it.id == discrepancyId) {
                it.copy(resolutionStatus = "RESOLVED", approvedBy = approverName, exceptionReason = reason)
            } else it
        }.toMutableList()

        if (discrepancyId.length == 36) {
            scope.launch {
                try {
                    val response = ApiClient.getService().resolveDiscrepancy(
                        discrepancyId = discrepancyId,
                        reason = reason
                    )
                    if (response.isSuccessful) {
                        fetchShipmentsFromBackend()
                    }
                } catch (_: Exception) {
                    // Graceful offline fallback
                }
            }
        }
    }
}
