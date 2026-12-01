package com.example.ordexa.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ordexa.data.remote.ApiClient
import com.example.ordexa.data.remote.dto.AiQueryRequestDto
import com.example.ordexa.data.repository.DispatchRepository
import com.example.ordexa.data.repository.InventoryRepository
import com.example.ordexa.data.repository.OrderRepository
import com.example.ordexa.ui.components.OrdexaTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(
    val id: String,
    val sender: String, // "USER" or "AI"
    val text: String,
    val engineLabel: String = "Gemini AI",
    val timestamp: String = "Just now"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    orderRepository: OrderRepository,
    inventoryRepository: InventoryRepository,
    dispatchRepository: DispatchRepository,
    onNavigateBack: () -> Unit,
    onLogoutConfirmed: () -> Unit
) {
    var queryInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var messages by remember {
        mutableStateOf(
            listOf(
                ChatMessage(
                    id = "MSG-0",
                    sender = "AI",
                    text = "Hello! I am Ordexa AI Assistant powered by Gemini & live factory telemetry. Ask me natural-language questions like:\n- 'What is the stock balance for SKU-BRK-001?'\n- 'Summarize active purchase orders'\n- 'Show open discrepancies and shipments'",
                    engineLabel = "Ordexa Gemini AI"
                )
            )
        )
    }

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun submitQuery(rawQuery: String) {
        val userText = rawQuery.trim()
        if (userText.isBlank() || isLoading) return

        val userMsg = ChatMessage(id = "MSG-${messages.size}", sender = "USER", text = userText)
        messages = messages + userMsg
        queryInput = ""
        isLoading = true

        coroutineScope.launch {
            val (replyText, engineLabel) = queryBackendAiOrFallback(
                query = userText,
                orderRepository = orderRepository,
                inventoryRepository = inventoryRepository,
                dispatchRepository = dispatchRepository
            )
            val aiMsg = ChatMessage(
                id = "MSG-${messages.size}",
                sender = "AI",
                text = replyText,
                engineLabel = engineLabel
            )
            messages = messages + aiMsg
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            OrdexaTopAppBar(
                title = "Ordexa AI Assistant",
                onNavigateBack = onNavigateBack,
                onLogoutConfirmed = onLogoutConfirmed
            )
        },
        bottomBar = {
            Surface(
                shadowElevation = 12.dp,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = { queryInput = it },
                        placeholder = { Text("Ask Gemini about stock, orders, dispatches...") },
                        singleLine = true,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF8FAFC),
                            unfocusedContainerColor = Color(0xFFF8FAFC),
                            focusedBorderColor = Color(0xFF0F4C75),
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { submitQuery(queryInput) },
                        enabled = !isLoading && queryInput.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                if (isLoading) Color(0xFF64748B) else Color(0xFF0F4C75),
                                shape = CircleShape
                            )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF1F5F9))
                .padding(padding)
        ) {
            // Quick Suggestion Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { queryInput = "What is the stock status of SKU-BRK-001?" },
                    label = { Text("SKU-BRK-001 Stock", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                    shape = RoundedCornerShape(16.dp),
                    colors = FilterChipDefaults.filterChipColors(containerColor = Color.White)
                )
                FilterChip(
                    selected = false,
                    onClick = { queryInput = "Summarize active orders and shipments" },
                    label = { Text("Orders & Shipments", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                    shape = RoundedCornerShape(16.dp),
                    colors = FilterChipDefaults.filterChipColors(containerColor = Color.White)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { msg ->
                    ChatBubble(message = msg)
                }
                if (isLoading) {
                    item {
                        ChatBubble(
                            message = ChatMessage(
                                id = "LOADING",
                                sender = "AI",
                                text = "Analyzing live factory telemetry...",
                                engineLabel = "Gemini AI"
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.sender == "USER"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) Color(0xFF0F4C75) else Color.White
            ),
            border = if (!isUser) BorderStroke(1.dp, Color(0xFFE2E8F0)) else null,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFF5B027), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(message.engineLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F4C75))
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUser) Color.White else Color(0xFF1B262C),
                    fontWeight = if (isUser) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

private suspend fun queryBackendAiOrFallback(
    query: String,
    orderRepository: OrderRepository,
    inventoryRepository: InventoryRepository,
    dispatchRepository: DispatchRepository
): Pair<String, String> = withContext(Dispatchers.IO) {
    try {
        val response = ApiClient.getService().queryAi(AiQueryRequestDto(query = query))
        if (response.isSuccessful && response.body() != null) {
            val body = response.body()!!
            val label = if (body.geminiPowered) "Gemini (${body.modelUsed})" else "Ordexa Live DB Engine"
            return@withContext Pair(body.answer, label)
        }
    } catch (_: Exception) {
        // Backend unreachable; fall through to local offline cache
    }

    Pair(processLocalOfflineQuery(query, orderRepository, inventoryRepository, dispatchRepository), "Offline Local Cache")
}

private suspend fun processLocalOfflineQuery(
    query: String,
    orderRepository: OrderRepository,
    inventoryRepository: InventoryRepository,
    dispatchRepository: DispatchRepository
): String {
    val raw = query.lowercase().replace(" ", "").replace("-", "").replace("_", "")
    val stocks = inventoryRepository.stockList.first()
    for (stock in stocks) {
        val normalizedSku = stock.sku.lowercase().replace("-", "").replace("_", "")
        if (raw.contains(normalizedSku)) {
            return "[Offline Cache] SKU ${stock.sku} (${stock.productName}):\n- Physical Stock: ${stock.physicalQty} ${stock.unitOfMeasure}\n- Reserved Stock: ${stock.reservedQty} ${stock.unitOfMeasure}\n- Available Balance: ${stock.availableQty} ${stock.unitOfMeasure}\n- Warehouse: ${stock.warehouseName}"
        }
    }

    return when {
        raw.contains("discrepanc") -> {
            val discList = dispatchRepository.discrepancies.first().filter { it.resolutionStatus == "OPEN" }
            if (discList.isNotEmpty()) {
                val d = discList.first()
                "[Offline Cache] ${discList.size} Open Discrepancy Found:\n- Type: ${d.discrepancyType}\n- Shipment: ${d.shipmentId}\n- Expected: ${d.expectedValue}\n- Observed: ${d.observedValue}"
            } else "All discrepancies are resolved."
        }
        raw.contains("shipment") || raw.contains("truck") || raw.contains("dispatch") -> {
            val shipList = dispatchRepository.shipments.first()
            "[Offline Cache] Total Shipments: ${shipList.size}\n" +
                shipList.joinToString("\n") { "- ${it.shipmentNumber}: ${it.status.label} -> ${it.destinationCity}" }
        }
        raw.contains("order") || raw.contains("po") -> {
            val orders = orderRepository.orders.first()
            "[Offline Cache] Active Orders (${orders.size}):\n" +
                orders.joinToString("\n") { "- ${it.externalPoNumber} (${it.customerName}): ${it.status.label}, ₹${String.format(java.util.Locale.US, "%.2f", it.totalAmount)}" }
        }
        else -> "Offline cache active: ${orderRepository.orders.first().size} orders, ${stocks.size} SKUs, ${dispatchRepository.shipments.first().size} shipments. Connect to backend for Gemini AI reasoning."
    }
}
