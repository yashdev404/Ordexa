package com.example.ordexa.data.repository

import com.example.ordexa.data.mock.MockData
import com.example.ordexa.data.remote.ApiClient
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

class DispatchRepository {
    private val _shipments = MutableStateFlow(MockData.sampleShipments.toMutableList())
    val shipments: Flow<List<Shipment>> = _shipments.asStateFlow()

    private val _discrepancies = MutableStateFlow(MockData.sampleDiscrepancies.toMutableList())
    val discrepancies: Flow<List<DiscrepancyLog>> = _discrepancies.asStateFlow()

    val availableTrucks: List<Truck> = MockData.sampleTrucks

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        fetchShipmentsFromBackend()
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
                        shipmentId = "00000000-0000-0000-0000-000000000500",
                        truckId = "00000000-0000-0000-0000-000000000400"
                    )
                )
            } catch (e: Exception) {
                // Graceful fallback
            }
        }

        return null // Success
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
                    shipmentId = "00000000-0000-0000-0000-000000000500",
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
    }
}
