package com.example.ordexa.data.repository

import com.example.ordexa.data.mock.MockData
import com.example.ordexa.data.remote.ApiClient
import com.example.ordexa.domain.model.ApprovalStatus
import com.example.ordexa.domain.model.ApprovalType
import com.example.ordexa.domain.model.EodShiftReport
import com.example.ordexa.domain.model.PendingApprovalItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ApprovalRepository {
    private val _pendingApprovals = MutableStateFlow(MockData.samplePendingApprovals)
    val pendingApprovals: Flow<List<PendingApprovalItem>> = _pendingApprovals.asStateFlow()

    private val _eodReport = MutableStateFlow(MockData.sampleEodReport)
    val eodReport: Flow<EodShiftReport> = _eodReport.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        fetchApprovalsAndEodFromBackend()
    }

    fun fetchApprovalsAndEodFromBackend(factoryId: String = "00000000-0000-0000-0000-000000000010") {
        scope.launch {
            try {
                val discResp = ApiClient.getService().getDiscrepancies()
                if (discResp.isSuccessful && !discResp.body().isNullOrEmpty()) {
                    val mapped = discResp.body()!!.map { dto ->
                        val approvalType = when (dto.discrepancyType.uppercase()) {
                            "DESTINATION_MISMATCH" -> ApprovalType.ROUTE_MISMATCH
                            "EXTRA_QUANTITY" -> ApprovalType.EXTRA_QUANTITY
                            "WRONG_SKU" -> ApprovalType.STOCK_ADJUSTMENT
                            else -> ApprovalType.DAMAGE_REPORT
                        }
                        val status = when (dto.resolutionStatus.uppercase()) {
                            "RESOLVED" -> ApprovalStatus.APPROVED
                            "REJECTED" -> ApprovalStatus.REJECTED
                            else -> ApprovalStatus.PENDING
                        }
                        PendingApprovalItem(
                            id = dto.id,
                            type = approvalType,
                            referenceId = dto.shipmentId?.take(8) ?: dto.id.take(8),
                            requestedBy = dto.detectedAtStage,
                            requestedAt = "Live Sync",
                            details = "Expected: ${dto.expectedValue} | Observed: ${dto.observedValue}",
                            impactSummary = dto.exceptionReason ?: dto.discrepancyType,
                            status = status,
                            approvedBy = dto.approvedBy,
                            actionNotes = dto.exceptionReason
                        )
                    }
                    _pendingApprovals.value = mapped.toMutableList()
                    updatePendingCount()
                }
            } catch (_: Exception) {
                // Keep offline cache
            }

            try {
                val eodResp = ApiClient.getService().getEodSummary(factoryId, null)
                if (eodResp.isSuccessful && eodResp.body() != null) {
                    val summary = eodResp.body()!!
                    val totalOrders = (summary["totalOrders"] as? Number)?.toInt()
                    val openDiscrepancies = (summary["openDiscrepancies"] as? Number)?.toInt()
                    if (totalOrders != null || openDiscrepancies != null) {
                        _eodReport.value = _eodReport.value.copy(
                            pendingApprovalsCount = openDiscrepancies ?: _eodReport.value.pendingApprovalsCount
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep offline cache
            }
        }
    }

    fun approveItem(id: String, approverName: String, notes: String? = null): Boolean {
        val reason = notes ?: "Approved by Authority ($approverName)"
        _pendingApprovals.value = _pendingApprovals.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = ApprovalStatus.APPROVED,
                    approvedBy = approverName,
                    actionNotes = reason
                )
            } else item
        }.toMutableList()
        updatePendingCount()

        if (id.length == 36) {
            scope.launch {
                try {
                    ApiClient.getService().resolveDiscrepancy(
                        discrepancyId = id,
                        reason = reason
                    )
                } catch (_: Exception) {
                    // Retain local state
                }
            }
        }
        return true
    }

    fun rejectItem(id: String, approverName: String, notes: String? = null): Boolean {
        val reason = notes ?: "Rejected by Authority ($approverName)"
        _pendingApprovals.value = _pendingApprovals.value.map { item ->
            if (item.id == id) {
                item.copy(
                    status = ApprovalStatus.REJECTED,
                    approvedBy = approverName,
                    actionNotes = reason
                )
            } else item
        }.toMutableList()
        updatePendingCount()

        if (id.length == 36) {
            scope.launch {
                try {
                    ApiClient.getService().resolveDiscrepancy(
                        discrepancyId = id,
                        reason = "REJECTED: $reason"
                    )
                } catch (_: Exception) {
                    // Retain local state
                }
            }
        }
        return true
    }

    fun sealEodShift(managerName: String): Boolean {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val current = _eodReport.value
        _eodReport.value = current.copy(
            isSealed = true,
            sealedAt = now,
            sealedBy = managerName
        )
        return true
    }

    private fun updatePendingCount() {
        val pendingCount = _pendingApprovals.value.count { it.status == ApprovalStatus.PENDING }
        _eodReport.value = _eodReport.value.copy(pendingApprovalsCount = pendingCount)
    }
}
