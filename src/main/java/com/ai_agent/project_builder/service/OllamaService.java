package com.ai_agent.project_builder.service;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;

@Service
public class OllamaService {

//    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    private final WebClient webClient;                          // ✅ instance field
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ✅ Reads OLLAMA_URL from environment variable (Railway injects this)
    public OllamaService(WebClient.Builder webClientBuilder,
                         @Value("${ollama.base-url}") String ollamaBaseUrl) {
        this.webClient = webClientBuilder
                .baseUrl(ollamaBaseUrl)  // ✅ no longer hardcoded
                .build();
    }

    // ✅ Streams each token from Ollama as it's generated
    public Flux<String> generateResponseStream(String prompt) {
        Map<String, Object> request = Map.of(
            "model", "phi3",
            "prompt", prompt,
            "stream", true
        );

        return webClient.post()
                .uri("/api/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToFlux(String.class)
                .mapNotNull(chunk -> {
                    try {
                        Map<?, ?> map = objectMapper.readValue(chunk, Map.class);
                        Boolean done = (Boolean) map.get("done");
                        if (Boolean.TRUE.equals(done)) return null;
                        String token = (String) map.get("response");
                        return token;
                    } catch (Exception e) {
                        return null;
                    }
                })
                .map(token -> token.replace(" ", "\u00A0"));
    }
//    public Map<String, Object> generateResponse(String prompt) {
//
//        String url = "http://localhost:11434/api/generate";
//
//        Map<String, Object> request = new HashMap<>();
//        request.put("model", "llama3");
//        request.put("prompt", prompt);
//        request.put("stream", false);
//
//        HttpHeaders headers = new HttpHeaders();
//        headers.setContentType(MediaType.APPLICATION_JSON);
//
//        HttpEntity<Map<String, Object>> entity =
//                new HttpEntity<>(request, headers);
//
//        ResponseEntity<Map> response =
//                restTemplate.postForEntity(url, entity, Map.class);
//
//        try {
//            // 🔥 Step 1: Extract string JSON
//            String rawJson = response.getBody().get("response").toString();
//
//            // 🔥 Step 2: Convert to real JSON
//            Map<String, Object> cleanJson =
//                    mapper.readValue(rawJson, Map.class);
//
//            return cleanJson;
//
//        } catch (Exception e) {
//            throw new RuntimeException("Failed to parse Ollama response: " + e.getMessage());
//        }
//    }
}
