package com.ordexa.backend.service;

import com.ordexa.backend.dto.DispatchDto;
import com.ordexa.backend.entity.DiscrepancyEntity;
import com.ordexa.backend.entity.OrderEntity;
import com.ordexa.backend.entity.OrderItemEntity;
import com.ordexa.backend.entity.ShipmentEntity;
import com.ordexa.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchServiceTest {

    @Mock private ShipmentRepository shipmentRepository;
    @Mock private DiscrepancyRepository discrepancyRepository;
    @Mock private TruckRepository truckRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private ProductRepository productRepository;

    private DispatchService dispatchService;

    @BeforeEach
    void setUp() {
        dispatchService = new DispatchService(
                shipmentRepository,
                discrepancyRepository,
                truckRepository,
                orderRepository,
                productRepository
        );
    }

    @Test
    void verifyBarcode_matchesManifestSkuAndMarksShipmentVerified() {
        UUID factoryId = UUID.randomUUID();
        UUID shipmentId = UUID.randomUUID();

        ShipmentEntity shipment = new ShipmentEntity();
        shipment.setId(shipmentId);
        shipment.setFactoryId(factoryId);
        shipment.setShipmentNumber("SHP-2026-001");
        shipment.setStatus("ASSIGNED");

        OrderItemEntity item = new OrderItemEntity();
        item.setSku("SKU-BRK-001");
        OrderEntity order = new OrderEntity();
        order.addLineItem(item);

        when(shipmentRepository.findById(shipmentId)).thenReturn(Optional.of(shipment));
        when(orderRepository.findByFactoryId(factoryId)).thenReturn(List.of(order));
        when(shipmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DispatchDto.BarcodeVerifyRequest request = new DispatchDto.BarcodeVerifyRequest();
        request.setShipmentId(shipmentId);
        request.setScannedSku("sku-brk-001");

        DispatchDto.BarcodeVerifyResponse response = dispatchService.verifyBarcode(request);

        assertTrue(response.isMatched());
        assertEquals("SKU-BRK-001", response.getScannedSku());
        assertEquals("VERIFIED", response.getShipmentStatus());
        assertNull(response.getDiscrepancyId());
    }

    @Test
    void verifyBarcode_mismatchedSkuLogsDiscrepancyAndFlagsExceptionReview() {
        UUID factoryId = UUID.randomUUID();
        UUID shipmentId = UUID.randomUUID();
        UUID discrepancyId = UUID.randomUUID();

        ShipmentEntity shipment = new ShipmentEntity();
        shipment.setId(shipmentId);
        shipment.setFactoryId(factoryId);
        shipment.setShipmentNumber("SHP-2026-001");
        shipment.setStatus("ASSIGNED");

        OrderItemEntity item = new OrderItemEntity();
        item.setSku("SKU-BRK-001");
        OrderEntity order = new OrderEntity();
        order.setId(UUID.randomUUID());
        order.addLineItem(item);

        when(shipmentRepository.findById(shipmentId)).thenReturn(Optional.of(shipment));
        when(orderRepository.findByFactoryId(factoryId)).thenReturn(List.of(order));
        when(discrepancyRepository.save(any())).thenAnswer(inv -> {
            DiscrepancyEntity saved = inv.getArgument(0);
            saved.setId(discrepancyId);
            return saved;
        });
        when(shipmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DispatchDto.BarcodeVerifyRequest request = new DispatchDto.BarcodeVerifyRequest();
        request.setShipmentId(shipmentId);
        request.setScannedSku("WRONG-SKU-999");

        DispatchDto.BarcodeVerifyResponse response = dispatchService.verifyBarcode(request);

        assertFalse(response.isMatched());
        assertEquals("EXCEPTION_REVIEW", response.getShipmentStatus());
        assertEquals(discrepancyId, response.getDiscrepancyId());
    }

    @Test
    void resolveDiscrepancy_restoresShipmentOutOfExceptionReview() {
        UUID discrepancyId = UUID.randomUUID();
        UUID shipmentId = UUID.randomUUID();
        UUID approverId = UUID.randomUUID();

        DiscrepancyEntity discrepancy = new DiscrepancyEntity();
        discrepancy.setId(discrepancyId);
        discrepancy.setShipmentId(shipmentId);
        discrepancy.setResolutionStatus("OPEN");

        ShipmentEntity shipment = new ShipmentEntity();
        shipment.setId(shipmentId);
        shipment.setTruckId(UUID.randomUUID());
        shipment.setStatus("EXCEPTION_REVIEW");

        when(discrepancyRepository.findById(discrepancyId)).thenReturn(Optional.of(discrepancy));
        when(discrepancyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(shipmentRepository.findById(shipmentId)).thenReturn(Optional.of(shipment));
        when(shipmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DiscrepancyEntity resolved = dispatchService.resolveDiscrepancy(discrepancyId, approverId, "Verified by manager");

        assertEquals("RESOLVED", resolved.getResolutionStatus());
        assertEquals(approverId, resolved.getApprovedBy());
        assertEquals("ASSIGNED", shipment.getStatus());
    }
}
