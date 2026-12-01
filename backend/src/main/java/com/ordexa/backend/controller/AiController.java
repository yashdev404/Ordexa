package com.ordexa.backend.controller;

import com.ordexa.backend.dto.AiDto;
import com.ordexa.backend.service.AiAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiAssistantService aiAssistantService;

    public AiController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @PostMapping("/query")
    public ResponseEntity<AiDto.AiQueryResponse> queryAssistant(@Valid @RequestBody AiDto.AiQueryRequest request) {
        return ResponseEntity.ok(aiAssistantService.answerQuery(request));
    }
}
