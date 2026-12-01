package com.ordexa.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public class DispatchDto {

    public static class TruckAssignRequest {
        @NotNull
        private UUID shipmentId;

        @NotNull
        private UUID truckId;

        public TruckAssignRequest() {}

        public UUID getShipmentId() { return shipmentId; }
        public void setShipmentId(UUID shipmentId) { this.shipmentId = shipmentId; }
        public UUID getTruckId() { return truckId; }
        public void setTruckId(UUID truckId) { this.truckId = truckId; }
    }

    public static class BarcodeVerifyRequest {
        @NotNull
        private UUID shipmentId;

        @NotBlank
        private String scannedSku;

        public BarcodeVerifyRequest() {}

        public UUID getShipmentId() { return shipmentId; }
        public void setShipmentId(UUID shipmentId) { this.shipmentId = shipmentId; }
        public String getScannedSku() { return scannedSku; }
        public void setScannedSku(String scannedSku) { this.scannedSku = scannedSku; }
    }

    public static class BarcodeVerifyResponse {
        private boolean matched;
        private String scannedSku;
        private UUID shipmentId;
        private String shipmentNumber;
        private String shipmentStatus;
        private String message;
        private UUID discrepancyId;

        public BarcodeVerifyResponse() {}

        public BarcodeVerifyResponse(boolean matched, String scannedSku, UUID shipmentId,
                                     String shipmentNumber, String shipmentStatus,
                                     String message, UUID discrepancyId) {
            this.matched = matched;
            this.scannedSku = scannedSku;
            this.shipmentId = shipmentId;
            this.shipmentNumber = shipmentNumber;
            this.shipmentStatus = shipmentStatus;
            this.message = message;
            this.discrepancyId = discrepancyId;
        }

        public boolean isMatched() { return matched; }
        public void setMatched(boolean matched) { this.matched = matched; }
        public String getScannedSku() { return scannedSku; }
        public void setScannedSku(String scannedSku) { this.scannedSku = scannedSku; }
        public UUID getShipmentId() { return shipmentId; }
        public void setShipmentId(UUID shipmentId) { this.shipmentId = shipmentId; }
        public String getShipmentNumber() { return shipmentNumber; }
        public void setShipmentNumber(String shipmentNumber) { this.shipmentNumber = shipmentNumber; }
        public String getShipmentStatus() { return shipmentStatus; }
        public void setShipmentStatus(String shipmentStatus) { this.shipmentStatus = shipmentStatus; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public UUID getDiscrepancyId() { return discrepancyId; }
        public void setDiscrepancyId(UUID discrepancyId) { this.discrepancyId = discrepancyId; }
    }
}
