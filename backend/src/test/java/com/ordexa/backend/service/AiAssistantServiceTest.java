package com.ordexa.backend.service;

import com.ordexa.backend.dto.AiDto;
import com.ordexa.backend.entity.InventoryStockEntity;
import com.ordexa.backend.entity.ProductEntity;
import com.ordexa.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiAssistantServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private InventoryStockRepository stockRepository;
    @Mock private ShipmentRepository shipmentRepository;
    @Mock private TruckRepository truckRepository;
    @Mock private DiscrepancyRepository discrepancyRepository;
    @Mock private ProductRepository productRepository;

    private AiAssistantService aiAssistantService;

    @BeforeEach
    void setUp() {
        aiAssistantService = new AiAssistantService(
                orderRepository,
                stockRepository,
                shipmentRepository,
                truckRepository,
                discrepancyRepository,
                productRepository
        );
    }

    @Test
    void answerQuery_returnsLiveDbFallbackWhenGeminiKeyNotConfigured() {
        InventoryStockEntity stock = new InventoryStockEntity();
        stock.setSku("SKU-BRK-001");
        stock.setPhysicalQty(1500);
        stock.setReservedQty(200);

        ProductEntity product = new ProductEntity(
                UUID.randomUUID(),
                "SKU-BRK-001",
                "Brembo Brake Rotor Disc 320mm",
                "PCS",
                new BigDecimal("4200.00")
        );

        when(orderRepository.findByFactoryId(any())).thenReturn(List.of());
        when(stockRepository.findByWarehouseId(any())).thenReturn(List.of(stock));
        when(shipmentRepository.findByFactoryId(any())).thenReturn(List.of());
        when(truckRepository.findByFactoryId(any())).thenReturn(List.of());
        when(discrepancyRepository.findAll()).thenReturn(List.of());
        when(productRepository.findByCompanyId(any())).thenReturn(List.of(product));

        AiDto.AiQueryRequest request = new AiDto.AiQueryRequest();
        request.setQuery("What is the stock balance for SKU-BRK-001?");

        AiDto.AiQueryResponse response = aiAssistantService.answerQuery(request);

        assertFalse(response.isGeminiPowered());
        assertEquals("ordexa-db-fallback", response.getModelUsed());
        assertTrue(response.getAnswer().contains("SKU-BRK-001"));
        assertTrue(response.getAnswer().contains("1500"));
        assertTrue(response.getAnswer().contains("1300"));
    }
}
