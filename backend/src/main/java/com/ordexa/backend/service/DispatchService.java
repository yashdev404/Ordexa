package com.ordexa.backend.service;

import com.ordexa.backend.dto.DispatchDto;
import com.ordexa.backend.entity.*;
import com.ordexa.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DispatchService {

    private static final UUID DEFAULT_COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final ShipmentRepository shipmentRepository;
    private final DiscrepancyRepository discrepancyRepository;
    private final TruckRepository truckRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public DispatchService(ShipmentRepository shipmentRepository,
                           DiscrepancyRepository discrepancyRepository,
                           TruckRepository truckRepository,
                           OrderRepository orderRepository,
                           ProductRepository productRepository) {
        this.shipmentRepository = shipmentRepository;
        this.discrepancyRepository = discrepancyRepository;
        this.truckRepository = truckRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    public List<ShipmentEntity> getShipmentsByFactory(UUID factoryId) {
        return shipmentRepository.findByFactoryId(factoryId);
    }

    public List<TruckEntity> getTrucksByFactory(UUID factoryId) {
        return truckRepository.findByFactoryId(factoryId);
    }

    @Transactional
    public ShipmentEntity assignTruck(DispatchDto.TruckAssignRequest request) {
        ShipmentEntity shipment = shipmentRepository.findById(request.getShipmentId())
                .orElseThrow(() -> new IllegalArgumentException("Shipment not found"));

        TruckEntity truck = truckRepository.findById(request.getTruckId())
                .orElseThrow(() -> new IllegalArgumentException("Truck not found"));

        if (!truck.getRouteName().toLowerCase().contains(shipment.getDestinationCity().toLowerCase())) {
            DiscrepancyEntity discrepancy = new DiscrepancyEntity();
            discrepancy.setShipmentId(shipment.getId());
            discrepancy.setDiscrepancyType("DESTINATION_MISMATCH");
            discrepancy.setExpectedValue(shipment.getDestinationCity() + " Route");
            discrepancy.setObservedValue(truck.getVehicleNumber() + " (" + truck.getRouteName() + ")");
            discrepancy.setDetectedAtStage("Truck Assignment");
            discrepancy.setResolutionStatus("OPEN");
            discrepancy.setExceptionReason("Vehicle route does not match shipment destination");
            discrepancyRepository.save(discrepancy);

            shipment.setTruckId(request.getTruckId());
            shipment.setStatus("EXCEPTION_REVIEW");
            return shipmentRepository.save(shipment);
        }

        shipment.setTruckId(request.getTruckId());
        shipment.setStatus("ASSIGNED");
        return shipmentRepository.save(shipment);
    }

    @Transactional
    public DispatchDto.BarcodeVerifyResponse verifyBarcode(DispatchDto.BarcodeVerifyRequest request) {
        ShipmentEntity shipment = shipmentRepository.findById(request.getShipmentId())
                .orElseThrow(() -> new IllegalArgumentException("Shipment not found"));

        String normalizedSku = request.getScannedSku().trim().toUpperCase();

        List<OrderEntity> factoryOrders = orderRepository.findByFactoryId(shipment.getFactoryId());
        Set<String> expectedSkus = factoryOrders.stream()
                .flatMap(order -> order.getLineItems().stream())
                .map(item -> item.getSku().trim().toUpperCase())
                .collect(Collectors.toSet());

        if (expectedSkus.isEmpty()) {
            expectedSkus = productRepository.findByCompanyId(DEFAULT_COMPANY_ID).stream()
                    .map(product -> product.getSku().trim().toUpperCase())
                    .collect(Collectors.toSet());
        }

        if (expectedSkus.contains(normalizedSku)) {
            if (!"DISPATCH_APPROVED".equalsIgnoreCase(shipment.getStatus())) {
                shipment.setStatus("VERIFIED");
                shipmentRepository.save(shipment);
            }
            return new DispatchDto.BarcodeVerifyResponse(
                    true,
                    normalizedSku,
                    shipment.getId(),
                    shipment.getShipmentNumber(),
                    shipment.getStatus(),
                    "Barcode " + normalizedSku + " verified against manifest for " + shipment.getShipmentNumber(),
                    null
            );
        }

        DiscrepancyEntity discrepancy = new DiscrepancyEntity();
        discrepancy.setShipmentId(shipment.getId());
        factoryOrders.stream().findFirst().ifPresent(order -> discrepancy.setOrderId(order.getId()));
        discrepancy.setDiscrepancyType("WRONG_SKU");
        discrepancy.setExpectedValue(String.join(", ", expectedSkus));
        discrepancy.setObservedValue(normalizedSku);
        discrepancy.setDetectedAtStage("Barcode Scan");
        discrepancy.setResolutionStatus("OPEN");
        discrepancy.setExceptionReason("Scanned SKU " + normalizedSku + " is not in shipment manifest");
        DiscrepancyEntity savedDiscrepancy = discrepancyRepository.save(discrepancy);

        shipment.setStatus("EXCEPTION_REVIEW");
        shipmentRepository.save(shipment);

        return new DispatchDto.BarcodeVerifyResponse(
                false,
                normalizedSku,
                shipment.getId(),
                shipment.getShipmentNumber(),
                shipment.getStatus(),
                "Mismatch Alert: Scanned " + normalizedSku + " is not in manifest. Flagged for Exception Review.",
                savedDiscrepancy.getId()
        );
    }

    @Transactional
    public ShipmentEntity approveDispatch(UUID shipmentId, UUID approvedBy) {
        ShipmentEntity shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new IllegalArgumentException("Shipment not found"));

        shipment.setApprovedBy(approvedBy);
        shipment.setStatus("DISPATCH_APPROVED");
        return shipmentRepository.save(shipment);
    }

    public List<DiscrepancyEntity> getDiscrepancies(String status) {
        if (status != null && !status.isBlank()) {
            return discrepancyRepository.findByResolutionStatus(status.trim().toUpperCase());
        }
        return discrepancyRepository.findAll();
    }

    @Transactional
    public DiscrepancyEntity resolveDiscrepancy(UUID discrepancyId, UUID approvedBy, String reason) {
        DiscrepancyEntity discrepancy = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new IllegalArgumentException("Discrepancy log not found"));

        discrepancy.setResolutionStatus("RESOLVED");
        discrepancy.setApprovedBy(approvedBy);
        discrepancy.setExceptionReason(reason);
        DiscrepancyEntity saved = discrepancyRepository.save(discrepancy);

        if (discrepancy.getShipmentId() != null) {
            shipmentRepository.findById(discrepancy.getShipmentId()).ifPresent(shipment -> {
                if ("EXCEPTION_REVIEW".equalsIgnoreCase(shipment.getStatus())) {
                    shipment.setStatus(shipment.getTruckId() != null ? "ASSIGNED" : "READY_FOR_ASSIGNMENT");
                    shipmentRepository.save(shipment);
                }
            });
        }
        return saved;
    }
}
