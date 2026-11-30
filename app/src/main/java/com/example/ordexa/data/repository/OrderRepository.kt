package com.example.ordexa.data.repository

import com.example.ordexa.data.mock.MockData
import com.example.ordexa.data.remote.ApiClient
import com.example.ordexa.data.remote.dto.OrderIngestRequestDto
import com.example.ordexa.data.remote.dto.OrderItemDto
import com.example.ordexa.domain.model.OrderItem
import com.example.ordexa.domain.model.OrderStatus
import com.example.ordexa.domain.model.PurchaseOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal

class OrderRepository {
    private val _orders = MutableStateFlow(MockData.sampleOrders.toMutableList())
    val orders: Flow<List<PurchaseOrder>> = _orders.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        fetchOrdersFromBackend()
    }

    fun fetchOrdersFromBackend(factoryId: String = "00000000-0000-0000-0000-000000000010") {
        scope.launch {
            try {
                val response = ApiClient.getService().getOrders(factoryId)
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val remoteOrders = response.body()!!.map { dto ->
                        PurchaseOrder(
                            id = dto.id,
                            externalPoNumber = dto.externalPoNumber,
                            customerName = dto.supplierName ?: "Customer",
                            orderDate = dto.orderDate,
                            requestedDeliveryDate = dto.requestedDeliveryDate ?: "",
                            priority = dto.priority,
                            status = when (dto.status.uppercase()) {
                                "APPROVED" -> OrderStatus.APPROVED
                                "VERIFIED" -> OrderStatus.VERIFIED
                                "RESERVED" -> OrderStatus.RESERVED
                                "PARTIALLY_DISPATCHED" -> OrderStatus.PARTIALLY_DISPATCHED
                                "COMPLETED" -> OrderStatus.COMPLETED
                                "CANCELLED" -> OrderStatus.CANCELLED
                                else -> OrderStatus.DRAFT
                            },
                            supplierName = dto.supplierName ?: "",
                            shipToAddress = dto.shipToAddress ?: "",
                            billToAddress = dto.billToAddress ?: "",
                            lineItems = dto.lineItems?.map { item ->
                                OrderItem(
                                    id = item.id,
                                    sku = item.sku,
                                    description = item.description ?: "",
                                    uom = item.uom,
                                    quantity = item.quantity,
                                    unitPrice = item.unitPrice.toDouble(),
                                    totalAmount = item.totalAmount.toDouble()
                                )
                            } ?: emptyList(),
                            subtotal = dto.subtotal.toDouble(),
                            gstAmount = dto.gstAmount.toDouble(),
                            totalAmount = dto.totalAmount.toDouble(),
                            deliveryInstructions = dto.deliveryInstructions ?: ""
                        )
                    }
                    _orders.value = remoteOrders.toMutableList()
                }
            } catch (e: Exception) {
                // Fallback to local state if network is unavailable
            }
        }
    }

    fun getOrderById(id: String): PurchaseOrder? {
        return _orders.value.find { it.id == id || it.externalPoNumber == id }
    }

    fun addOrder(order: PurchaseOrder): Boolean {
        if (_orders.value.any { it.externalPoNumber == order.externalPoNumber }) {
            return false // Duplicate PO check
        }
        _orders.value = (_orders.value + order).toMutableList()

        // Sync with backend service asynchronously
        scope.launch {
            try {
                val requestDto = OrderIngestRequestDto(
                    companyId = "00000000-0000-0000-0000-000000000001",
                    factoryId = "00000000-0000-0000-0000-000000000010",
                    customerId = "00000000-0000-0000-0000-000000000200",
                    externalPoNumber = order.externalPoNumber,
                    orderDate = order.orderDate,
                    requestedDeliveryDate = order.requestedDeliveryDate.ifBlank { null },
                    priority = order.priority,
                    supplierName = order.supplierName,
                    shipToAddress = order.shipToAddress,
                    billToAddress = order.billToAddress,
                    deliveryInstructions = order.deliveryInstructions.ifBlank { null },
                    lineItems = order.lineItems.map {
                        OrderItemDto(
                            productId = "00000000-0000-0000-0000-000000000300",
                            sku = it.sku,
                            description = it.description,
                            uom = it.uom,
                            quantity = it.quantity,
                            unitPrice = BigDecimal.valueOf(it.unitPrice)
                        )
                    }
                )
                ApiClient.getService().ingestOrder(requestDto)
            } catch (e: Exception) {
                // Gracefully retain local state
            }
        }
        return true
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        _orders.value = _orders.value.map {
            if (it.id == orderId) it.copy(status = newStatus) else it
        }.toMutableList()

        scope.launch {
            try {
                ApiClient.getService().updateOrderStatus(orderId, newStatus.name)
            } catch (e: Exception) {
                // Ignore network error on status update
            }
        }
    }
}
