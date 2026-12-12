package com.example.buildpro.controller;

import com.example.buildpro.service.GeminiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final GeminiService geminiService;

    public ChatController(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    @PostMapping
    public Map<String, String> chat(@RequestBody Map<String, String> payload) {
        log.info("Message : {}, Log_id : {}, Error Code : {}", "Received chat request via REST API", "CHAT_POST_001", "NONE");

        if (payload == null || !payload.containsKey("message") || payload.get("message").isBlank()) {
            log.warn("Message : {}, Log_id : {}, Error Code : {}", "Chat request missing message payload", "CHAT_POST_002", "ERR_INVALID_INPUT");
            return Map.of("response", "Message cannot be empty");
        }

        try {
            String userMessage = payload.get("message");
            String response = geminiService.getChatResponse(userMessage);
            log.info("Message : {}, Log_id : {}, Error Code : {}", "Successfully generated chat response", "CHAT_POST_003", "NONE");
            return Map.of("response", response);
        } catch (Exception e) {
            log.error("Message : {}, Log_id : {}, Error Code : {}", "Failed to generate chat response: " + e.getMessage(), "CHAT_POST_004", "ERR_CHAT_SERVICE");
            throw e;
        }
    }
}