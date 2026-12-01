package com.ordexa.backend.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public class AiDto {

    public static class AiQueryRequest {
        @NotBlank(message = "Query cannot be blank")
        private String query;
        private UUID factoryId;
        private UUID warehouseId;

        public AiQueryRequest() {}

        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public UUID getFactoryId() { return factoryId; }
        public void setFactoryId(UUID factoryId) { this.factoryId = factoryId; }
        public UUID getWarehouseId() { return warehouseId; }
        public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    }

    public static class AiQueryResponse {
        private String answer;
        private String modelUsed;
        private boolean geminiPowered;

        public AiQueryResponse() {}

        public AiQueryResponse(String answer, String modelUsed, boolean geminiPowered) {
            this.answer = answer;
            this.modelUsed = modelUsed;
            this.geminiPowered = geminiPowered;
        }

        public String getAnswer() { return answer; }
        public void setAnswer(String answer) { this.answer = answer; }
        public String getModelUsed() { return modelUsed; }
        public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
        public boolean isGeminiPowered() { return geminiPowered; }
        public void setGeminiPowered(boolean geminiPowered) { this.geminiPowered = geminiPowered; }
    }
}
