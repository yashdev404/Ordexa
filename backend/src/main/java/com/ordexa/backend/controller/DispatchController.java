package com.ordexa.backend.controller;

import com.ordexa.backend.dto.DispatchDto;
import com.ordexa.backend.entity.DiscrepancyEntity;
import com.ordexa.backend.entity.ShipmentEntity;
import com.ordexa.backend.entity.TruckEntity;
import com.ordexa.backend.service.DispatchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;

    public DispatchController(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @GetMapping("/shipments")
    public ResponseEntity<List<ShipmentEntity>> getShipments(@RequestParam UUID factoryId) {
        return ResponseEntity.ok(dispatchService.getShipmentsByFactory(factoryId));
    }

    @GetMapping("/trucks")
    public ResponseEntity<List<TruckEntity>> getTrucks(@RequestParam UUID factoryId) {
        return ResponseEntity.ok(dispatchService.getTrucksByFactory(factoryId));
    }

    @PostMapping("/assign-truck")
    public ResponseEntity<ShipmentEntity> assignTruck(@Valid @RequestBody DispatchDto.TruckAssignRequest request) {
        return ResponseEntity.ok(dispatchService.assignTruck(request));
    }

    @PostMapping("/verify-barcode")
    public ResponseEntity<DispatchDto.BarcodeVerifyResponse> verifyBarcode(
            @Valid @RequestBody DispatchDto.BarcodeVerifyRequest request) {
        return ResponseEntity.ok(dispatchService.verifyBarcode(request));
    }

    @PostMapping("/shipments/{id}/approve")
    public ResponseEntity<ShipmentEntity> approveDispatch(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID approvedBy) {
        UUID approver = approvedBy != null ? approvedBy : UUID.fromString("00000000-0000-0000-0000-000000001000");
        return ResponseEntity.ok(dispatchService.approveDispatch(id, approver));
    }

    @PostMapping("/resolve-discrepancy/{id}")
    public ResponseEntity<DiscrepancyEntity> resolveDiscrepancy(
            @PathVariable UUID id,
            @RequestParam UUID approvedBy,
            @RequestParam String reason) {
        return ResponseEntity.ok(dispatchService.resolveDiscrepancy(id, approvedBy, reason));
    }
}
