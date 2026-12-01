package com.example.ordexa

import com.example.ordexa.data.repository.DispatchRepository
import com.example.ordexa.domain.model.Truck
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DispatchRepositoryTest {

    private lateinit var dispatchRepository: DispatchRepository

    @Before
    fun setUp() {
        dispatchRepository = DispatchRepository()
    }

    @Test
    fun `test truck route mismatch triggers exception review and discrepancy log`() = runBlocking {
        val shipmentId = "SHP-2041" // Destination: Delhi
        val mismatchedTruck = Truck(
            id = "TRK-PB",
            vehicleNumber = "PB-65-TEST",
            driverName = "Driver A",
            driverPhone = "99999",
            routeName = "Chandigarh Route", // Mismatched route!
            capacityKg = 5000.0
        )

        val errorMsg = dispatchRepository.assignTruckToShipment(shipmentId, mismatchedTruck)
        assertNotNull("Error message should be returned for route mismatch", errorMsg)
        assertTrue("Error message should indicate Route Mismatch", errorMsg!!.contains("Route Mismatch"))

        val latestDiscrepancy = dispatchRepository.discrepancies.first().firstOrNull()
        assertNotNull(latestDiscrepancy)
        assertEquals("DESTINATION_MISMATCH", latestDiscrepancy?.discrepancyType)
    }

    @Test
    fun `test barcode verification logs WRONG_SKU discrepancy on mismatch`() = runBlocking {
        val result = dispatchRepository.verifyBarcode("SHP-2001", "BAD-SKU-999")
        assertFalse("Mismatched SKU should fail verification", result.matched)

        val latestDiscrepancy = dispatchRepository.discrepancies.first().firstOrNull()
        assertNotNull(latestDiscrepancy)
        assertEquals("WRONG_SKU", latestDiscrepancy?.discrepancyType)
        assertEquals("BAD-SKU-999", latestDiscrepancy?.observedValue)
    }

    @Test
    fun `test barcode verification succeeds for manifest SKU`() = runBlocking {
        val result = dispatchRepository.verifyBarcode("SHP-2001", "sku-brk-001")
        assertTrue("Manifest SKU should verify successfully", result.matched)
        assertEquals("SKU-BRK-001", result.scannedSku)
    }
}
