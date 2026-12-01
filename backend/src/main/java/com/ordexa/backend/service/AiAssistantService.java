package com.ordexa.backend.service;

import com.ordexa.backend.dto.AiDto;
import com.ordexa.backend.entity.*;
import com.ordexa.backend.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantService.class);
    private static final UUID DEFAULT_FACTORY_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");
    private static final UUID DEFAULT_WAREHOUSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000100");
    private static final UUID DEFAULT_COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final OrderRepository orderRepository;
    private final InventoryStockRepository stockRepository;
    private final ShipmentRepository shipmentRepository;
    private final TruckRepository truckRepository;
    private final DiscrepancyRepository discrepancyRepository;
    private final ProductRepository productRepository;
    private final RestClient restClient;

    @Value("${ordexa.ai.gemini-api-key:}")
    private String geminiApiKey;

    @Value("${ordexa.ai.gemini-model:gemini-2.5-flash}")
    private String geminiModel;

    public AiAssistantService(
            OrderRepository orderRepository,
            InventoryStockRepository stockRepository,
            ShipmentRepository shipmentRepository,
            TruckRepository truckRepository,
            DiscrepancyRepository discrepancyRepository,
            ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.stockRepository = stockRepository;
        this.shipmentRepository = shipmentRepository;
        this.truckRepository = truckRepository;
        this.discrepancyRepository = discrepancyRepository;
        this.productRepository = productRepository;
        this.restClient = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .build();
    }

    @Transactional(readOnly = true)
    public AiDto.AiQueryResponse answerQuery(AiDto.AiQueryRequest request) {
        UUID factoryId = request.getFactoryId() != null ? request.getFactoryId() : DEFAULT_FACTORY_ID;
        UUID warehouseId = request.getWarehouseId() != null ? request.getWarehouseId() : DEFAULT_WAREHOUSE_ID;

        List<OrderEntity> orders = orderRepository.findByFactoryId(factoryId);
        List<InventoryStockEntity> stocks = stockRepository.findByWarehouseId(warehouseId);
        List<ShipmentEntity> shipments = shipmentRepository.findByFactoryId(factoryId);
        List<TruckEntity> trucks = truckRepository.findByFactoryId(factoryId);
        List<DiscrepancyEntity> discrepancies = discrepancyRepository.findAll();
        List<ProductEntity> products = productRepository.findByCompanyId(DEFAULT_COMPANY_ID);

        String contextSnapshot = buildOperationalContext(orders, stocks, shipments, trucks, discrepancies, products);

        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String geminiReply = callGeminiApi(request.getQuery(), contextSnapshot);
                if (geminiReply != null && !geminiReply.isBlank()) {
                    return new AiDto.AiQueryResponse(geminiReply.trim(), geminiModel, true);
                }
            } catch (Exception ex) {
                log.warn("Gemini API call failed, falling back to live DB operational engine: {}", ex.getMessage());
            }
        }

        String fallbackReply = buildDatabaseFallbackReply(request.getQuery(), orders, stocks, shipments, trucks, discrepancies, products);
        return new AiDto.AiQueryResponse(fallbackReply, "ordexa-db-fallback", false);
    }

    @SuppressWarnings("unchecked")
    private String callGeminiApi(String userQuery, String operationalContext) {
        String systemPrompt = """
                You are Ordexa AI, an enterprise factory operations, inventory, and dispatch assistant.
                Answer the user's question concisely and accurately using ONLY the live database snapshot below.
                If a requested item does not exist in the snapshot, state that clearly. Use INR (₹) for currency.

                === LIVE FACTORY DATABASE SNAPSHOT ===
                """ + operationalContext;

        Map<String, Object> payload = Map.of(
                "system_instruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userQuery))
                        )
                ),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "maxOutputTokens", 512
                )
        );

        Map<String, Object> response = restClient.post()
                .uri("/v1beta/models/{model}:generateContent?key={key}", geminiModel, geminiApiKey.trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(Map.class);

        if (response == null) return null;
        Object candidatesObj = response.get("candidates");
        if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) return null;

        Object firstCandidate = candidates.get(0);
        if (!(firstCandidate instanceof Map<?, ?> candidateMap)) return null;

        Object contentObj = candidateMap.get("content");
        if (!(contentObj instanceof Map<?, ?> contentMap)) return null;

        Object partsObj = contentMap.get("parts");
        if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) return null;

        Object firstPart = parts.get(0);
        if (firstPart instanceof Map<?, ?> partMap && partMap.get("text") != null) {
            return partMap.get("text").toString();
        }
        return null;
    }

    private String buildOperationalContext(
            List<OrderEntity> orders,
            List<InventoryStockEntity> stocks,
            List<ShipmentEntity> shipments,
            List<TruckEntity> trucks,
            List<DiscrepancyEntity> discrepancies,
            List<ProductEntity> products) {
        StringBuilder sb = new StringBuilder();

        sb.append("PRODUCTS (").append(products.size()).append("):\n");
        for (ProductEntity p : products) {
            sb.append("- ").append(p.getSku()).append(" | ").append(p.getName())
                    .append(" | UOM: ").append(p.getUom())
                    .append(" | Unit Price: ₹").append(p.getUnitPrice()).append("\n");
        }

        sb.append("\nINVENTORY STOCK (").append(stocks.size()).append("):\n");
        for (InventoryStockEntity s : stocks) {
            sb.append("- SKU: ").append(s.getSku())
                    .append(" | Physical: ").append(s.getPhysicalQty())
                    .append(" | Reserved: ").append(s.getReservedQty())
                    .append(" | Available: ").append(s.getAvailableQty()).append("\n");
        }

        sb.append("\nPURCHASE ORDERS (").append(orders.size()).append("):\n");
        for (OrderEntity o : orders) {
            sb.append("- PO: ").append(o.getExternalPoNumber())
                    .append(" | Supplier: ").append(o.getSupplierName())
                    .append(" | Status: ").append(o.getStatus())
                    .append(" | Total: ₹").append(o.getTotalAmount())
                    .append(" | Priority: ").append(o.getPriority()).append("\n");
        }

        sb.append("\nSHIPMENTS (").append(shipments.size()).append("):\n");
        for (ShipmentEntity sh : shipments) {
            sb.append("- ").append(sh.getShipmentNumber())
                    .append(" | Dest: ").append(sh.getDestinationCity())
                    .append(" | Status: ").append(sh.getStatus())
                    .append(" | Loaded: ").append(sh.getLoadedUnits()).append("/").append(sh.getTotalUnits())
                    .append(" | TruckId: ").append(sh.getTruckId()).append("\n");
        }

        sb.append("\nFLEET TRUCKS (").append(trucks.size()).append("):\n");
        for (TruckEntity t : trucks) {
            sb.append("- ").append(t.getVehicleNumber())
                    .append(" | Driver: ").append(t.getDriverName())
                    .append(" | Route: ").append(t.getRouteName())
                    .append(" | Status: ").append(t.getStatus()).append("\n");
        }

        sb.append("\nDISCREPANCY LOGS (").append(discrepancies.size()).append("):\n");
        for (DiscrepancyEntity d : discrepancies) {
            sb.append("- Type: ").append(d.getDiscrepancyType())
                    .append(" | Stage: ").append(d.getDetectedAtStage())
                    .append(" | Expected: ").append(d.getExpectedValue())
                    .append(" | Observed: ").append(d.getObservedValue())
                    .append(" | Status: ").append(d.getResolutionStatus()).append("\n");
        }

        return sb.toString();
    }

    private String buildDatabaseFallbackReply(
            String query,
            List<OrderEntity> orders,
            List<InventoryStockEntity> stocks,
            List<ShipmentEntity> shipments,
            List<TruckEntity> trucks,
            List<DiscrepancyEntity> discrepancies,
            List<ProductEntity> products) {
        String normalized = query.toLowerCase().replace(" ", "").replace("-", "").replace("_", "");

        for (InventoryStockEntity stock : stocks) {
            String normalizedSku = stock.getSku().toLowerCase().replace("-", "").replace("_", "");
            if (normalized.contains(normalizedSku)) {
                String productName = products.stream()
                        .filter(p -> p.getSku().equalsIgnoreCase(stock.getSku()))
                        .map(ProductEntity::getName)
                        .findFirst()
                        .orElse(stock.getSku());
                return String.format(
                        "[Live Stock Analysis] %s (%s):\n- Physical Stock: %d PCS\n- Reserved Stock: %d PCS\n- Available Stock: %d PCS",
                        stock.getSku(), productName, stock.getPhysicalQty(), stock.getReservedQty(), stock.getAvailableQty()
                );
            }
        }

        if (normalized.contains("discrepanc") || normalized.contains("mismatch") || normalized.contains("exception")) {
            List<DiscrepancyEntity> open = discrepancies.stream()
                    .filter(d -> "OPEN".equalsIgnoreCase(d.getResolutionStatus()))
                    .toList();
            if (open.isEmpty()) {
                return "All logged discrepancies are currently resolved (0 open exceptions).";
            }
            StringBuilder sb = new StringBuilder("[Open Discrepancies: " + open.size() + "]\n");
            for (DiscrepancyEntity d : open) {
                sb.append("- ").append(d.getDiscrepancyType())
                        .append(" (Expected: ").append(d.getExpectedValue())
                        .append(", Observed: ").append(d.getObservedValue()).append(")\n");
            }
            return sb.toString().trim();
        }

        if (normalized.contains("shipment") || normalized.contains("truck") || normalized.contains("dispatch")) {
            StringBuilder sb = new StringBuilder("[Logistics Summary] " + shipments.size() + " Shipments, " + trucks.size() + " Trucks:\n");
            for (ShipmentEntity sh : shipments) {
                sb.append("- ").append(sh.getShipmentNumber()).append(" -> ").append(sh.getDestinationCity())
                        .append(" [").append(sh.getStatus()).append("]\n");
            }
            return sb.toString().trim();
        }

        if (normalized.contains("order") || normalized.contains("po")) {
            StringBuilder sb = new StringBuilder("[Orders Summary] " + orders.size() + " Active Purchase Orders:\n");
            for (OrderEntity o : orders) {
                sb.append("- ").append(o.getExternalPoNumber()).append(" (").append(o.getSupplierName())
                        .append(") | Status: ").append(o.getStatus())
                        .append(" | Total: ₹").append(o.getTotalAmount()).append("\n");
            }
            return sb.toString().trim();
        }

        return String.format(
                "Live Factory Snapshot: %d Orders, %d SKUs in stock, %d Shipments, %d Open Discrepancies. Ask about any SKU (e.g., 'SKU-BRK-001'), orders, shipments, or discrepancies. (Set GEMINI_API_KEY on backend to enable full generative reasoning.)",
                orders.size(), stocks.size(), shipments.size(),
                discrepancies.stream().filter(d -> "OPEN".equalsIgnoreCase(d.getResolutionStatus())).count()
        );
    }
}
