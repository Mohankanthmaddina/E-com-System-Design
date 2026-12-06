package com.example.buildpro.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

@Service
public class GeminiService {

    private static final Logger logger = LoggerFactory.getLogger(GeminiService.class);

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    private final RestClient restClient;

    public GeminiService(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    public String getChatResponse(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return "Please enter a message.";
        }

        String url = this.apiUrl;
        String key = this.apiKey;
        if (url == null || url.isBlank() || key == null || key.isBlank()) {
            logger.error("Gemini API configuration is missing (apiUrl or apiKey is blank).");
            return "I'm having trouble connecting to my brain right now. Please try again later.";
        }

        try {
            String systemPrompt = """
                    You are a helpful assistant for a E-commerce Marketplace application.
                    Here is the map of the application:
                    - Home: /
                    - Login: /login
                    - Cart: /cart
                    - Categories: /categories
                    - Checkout: /checkout
                    - Products: /products
                    - Profile: /profile
                    - Orders: /orders
                    - Edit Profile: /profile/edit

                    Rules:
                    1. If the user asks to navigate to any page (orders, cart, login, home, products, etc.), you MUST strictly include the tag [[NAVIGATE: <url>]] in your response. Example: [[NAVIGATE: /cart/view]] or [[NAVIGATE: /profile]]
                    2. Answer questions about what the application can do based on the map above.
                    3. Be concise and friendly.
                    4. Don't expose any confidential data
                    5. Don't expose any API keys
                    6. Don't expose any database credentials
                    7. DETECT the language and script of the user's input (including transliterated text, e.g., Telugu written in English characters like 'Nenu orders chudali').
                    8. TRANSLATE the intent to English internally to match against the application map.
                    9. GENERATE the response in the SAME language and SAME script/style as the user's input. (e.g., If user types transliterated Telugu, reply in transliterated Telugu).

                    User Message:
                    """
                    + userMessage;

            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(
                            Map.of("parts", List.of(
                                    Map.of("text", systemPrompt)))));

            // Use header for API key
            Map<String, Object> response = restClient.post()
                    .uri(url)
                    .header("x-goog-api-key", key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Objects.requireNonNull(requestBody))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            return extractTextFromResponse(response);

        } catch (Exception e) {
            logger.error("Error calling Gemini API", e);
            return "I'm having trouble connecting to my brain right now. Please try again later.";
        }
    }

    /**
     * Async wrapper — runs getChatResponse() on the dedicated aiTaskExecutor pool.
     * The ChatController should call this instead of getChatResponse() directly,
     * so the Gemini HTTP call never blocks a Tomcat thread.
     */
    @Async("aiTaskExecutor")
    public CompletableFuture<String> getChatResponseAsync(String userMessage) {
        return CompletableFuture.completedFuture(getChatResponse(userMessage));
    }

    private String extractTextFromResponse(Map<String, Object> response) {
        if (response == null || !response.containsKey("candidates")) {
            return "No response generated.";
        }

        Object candidatesObj = response.get("candidates");
        if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) {
            return "No candidates returned.";
        }

        Object firstCandidateObj = candidates.get(0);
        if (!(firstCandidateObj instanceof Map<?, ?> firstCandidate)) {
            return "No response generated.";
        }

        Object contentObj = firstCandidate.get("content");
        if (!(contentObj instanceof Map<?, ?> content)) {
            return "No response generated.";
        }

        Object partsObj = content.get("parts");
        if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) {
            return "";
        }

        Object firstPartObj = parts.get(0);
        if (!(firstPartObj instanceof Map<?, ?> firstPart)) {
            return "";
        }

        Object textObj = firstPart.get("text");
        return textObj instanceof String text ? text : "";
    }
}
