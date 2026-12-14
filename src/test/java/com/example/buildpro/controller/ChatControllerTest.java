package com.example.buildpro.controller;

import com.example.buildpro.config.JwtAuthenticationFilter;
import com.example.buildpro.config.SecurityConfig;
import com.example.buildpro.service.CustomUserDetailsService;
import com.example.buildpro.service.GeminiService;
import com.example.buildpro.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@TestPropertySource(properties = {
        "jwt.secret=dGVzdC1zZWNyZXQta2V5LWZvci1qd3QtdGVzdGluZy0xMjM0NTY3ODkw"
})
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GeminiService geminiService;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void chat_ValidMessage_ReturnsAiResponse() throws Exception {
        when(geminiService.getChatResponse("Suggest cement")).thenReturn("Try UltraTech OPC 53");

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("message", "Suggest cement"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response").value("Try UltraTech OPC 53"));
    }

    @Test
    void chat_BlankMessage_ReturnsValidationMessage() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("message", "   "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response").value("Message cannot be empty"));
    }
}
