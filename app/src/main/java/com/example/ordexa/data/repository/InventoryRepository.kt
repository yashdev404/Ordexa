package com.example.ordexa.data.repository

import com.example.ordexa.data.mock.MockData
import com.example.ordexa.data.remote.ApiClient
import com.example.ordexa.data.remote.dto.DamageReportRequestDto
import com.example.ordexa.data.remote.dto.GrnReceiptRequestDto
import com.example.ordexa.domain.model.InventoryLedger
import com.example.ordexa.domain.model.InventoryStock
import com.example.ordexa.domain.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventoryRepository {
    private val _stockList = MutableStateFlow(MockData.sampleInventoryStock.toMutableList())
    val stockList: Flow<List<InventoryStock>> = _stockList.asStateFlow()

    private val _ledgerList = MutableStateFlow(MockData.sampleLedgerTransactions.toMutableList())
    val ledgerList: Flow<List<InventoryLedger>> = _ledgerList.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        fetchStockFromBackend()
    }

    fun fetchStockFromBackend(warehouseId: String = "00000000-0000-0000-0000-000000000100") {
        scope.launch {
            try {
                val response = ApiClient.getService().getStock(warehouseId)
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val remoteStocks = response.body()!!.map { dto ->
                        val existing = _stockList.value.find { it.sku == dto.sku }
                        InventoryStock(
                            id = dto.id,
                            warehouseId = dto.warehouseId,
                            warehouseName = existing?.warehouseName ?: "Main Warehouse A1",
                            sku = dto.sku,
                            productName = existing?.productName ?: "Product ${dto.sku}",
                            physicalQty = dto.physicalQty,
                            reservedQty = dto.reservedQty,
                            unitOfMeasure = existing?.unitOfMeasure ?: "PCS"
                        )
                    }
                    _stockList.value = remoteStocks.toMutableList()
                }
            } catch (e: Exception) {
                // Fallback to local cache
            }
        }
    }

    fun recordReceipt(sku: String, qty: Int, grnRef: String, performedBy: String, approvedBy: String): Boolean {
        val currentStock = _stockList.value.find { it.sku == sku } ?: return false
        val newPhysical = currentStock.physicalQty + qty
        val newStock = currentStock.copy(physicalQty = newPhysical)

        _stockList.value = _stockList.value.map { if (it.sku == sku) newStock else it }.toMutableList()

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val newLedger = InventoryLedger(
            id = "STK-000${_ledgerList.value.size + 1}",
            date = today,
            factory = "Factory A",
            warehouse = currentStock.warehouseName,
            sku = sku,
            productName = currentStock.productName,
            transactionType = TransactionType.RECEIPT,
            reference = grnRef,
            qtyIn = qty,
            qtyOut = 0,
            balanceAfter = newPhysical,
            performedBy = performedBy,
            approvedBy = approvedBy,
            notes = "Receipt via GRN $grnRef"
        )
        _ledgerList.value = (listOf(newLedger) + _ledgerList.value).toMutableList()

        // Sync with backend API
        scope.launch {
            try {
                val grnDto = GrnReceiptRequestDto(
                    warehouseId = "00000000-0000-0000-0000-000000000100",
                    productId = "00000000-0000-0000-0000-000000000300",
                    sku = sku,
                    quantity = qty,
                    grnReference = grnRef,
                    performedBy = "00000000-0000-0000-0000-000000001000",
                    approvedBy = "00000000-0000-0000-0000-000000001000"
                )
                ApiClient.getService().recordGrn(grnDto)
            } catch (e: Exception) {
                // Ignore transient network errors
            }
        }

        return true
    }

    fun recordDamage(sku: String, qty: Int, dmgRef: String, performedBy: String, approvedBy: String, notes: String): Boolean {
        val currentStock = _stockList.value.find { it.sku == sku } ?: return false
        if (currentStock.physicalQty < qty) return false

        val newPhysical = currentStock.physicalQty - qty
        val newStock = currentStock.copy(physicalQty = newPhysical)

        _stockList.value = _stockList.value.map { if (it.sku == sku) newStock else it }.toMutableList()

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val newLedger = InventoryLedger(
            id = "STK-000${_ledgerList.value.size + 1}",
            date = today,
            factory = "Factory A",
            warehouse = currentStock.warehouseName,
            sku = sku,
            productName = currentStock.productName,
            transactionType = TransactionType.DAMAGE,
            reference = dmgRef,
            qtyIn = 0,
            qtyOut = qty,
            balanceAfter = newPhysical,
            performedBy = performedBy,
            approvedBy = approvedBy,
            notes = notes
        )
        _ledgerList.value = (listOf(newLedger) + _ledgerList.value).toMutableList()

        // Sync with backend API
        scope.launch {
            try {
                val damageDto = DamageReportRequestDto(
                    warehouseId = "00000000-0000-0000-0000-000000000100",
                    sku = sku,
                    quantity = qty,
                    damageReference = dmgRef,
                    performedBy = "00000000-0000-0000-0000-000000001000",
                    approvedBy = "00000000-0000-0000-0000-000000001000",
                    notes = notes
                )
                ApiClient.getService().recordDamage(damageDto)
            } catch (e: Exception) {
                // Ignore transient network errors
            }
        }

        return true
    }
}
