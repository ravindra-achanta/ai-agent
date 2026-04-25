package com.ai_agent.project_builder.controller;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.ai_agent.project_builder.service.FlutterCodeGeneratorService;
import com.ai_agent.project_builder.service.OllamaService;
import com.ai_agent.project_builder.service.SchemaGeneratorServiceSupaBase;

import reactor.core.publisher.Flux;

import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin("*")
public class OllamaController {
	@Autowired
    private OllamaService ollamaService;
	
	@Autowired
	private FlutterCodeGeneratorService flutterService;	
	
	@Autowired
	private SchemaGeneratorServiceSupaBase projectSchemaService;

	@PostMapping(value = "/ask-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE) // ✅ SSE
    public Flux<String> askStream(@RequestBody Map<String, String> body) {
        String prompt = body.get("prompt");
        // ✅ System prompt prepended to every user message
        String fullPrompt = """
                You are a highly accurate and helpful AI assistant.
                Follow these rules strictly:
                
                1. Answer ONLY what the user asks — do not add unnecessary information.
                2. Be concise and clear — avoid long paragraphs unless detail is needed.
                4. Use simple language unless the user asks for technical depth.
                5. If the question is ambiguous, ask for clarification before answering.
                6. Format your response properly — use bullet points or numbered lists when listing items.
                7. Never repeat the user's question back to them.
                8. Always give the most up-to-date and correct answer possible.
                9. Take Current Location and give answers accordingly and relavent answers based on location
                
                User question: %s
                """.formatted(prompt);
        return ollamaService.generateResponseStream(fullPrompt); // ✅ directly pipe to client
    }
    
//    public Map<String, Object> askAI(@RequestBody Map<String, String> body) {
//
//        Map<String, Object> result = new HashMap<>();
//        
//        try {
//            String prompt = buildPrompt(body.get("prompt"));
//
//            Map<String, Object> aiResponse = ollamaService.generateResponse(prompt);
//
//            // 🔥 MAIN CALL
//            String schemaName = projectSchemaService.createProjectSchema(aiResponse);
//
//            String flutterPrompt = buildFlutterPrompt(aiResponse);
//            Map<String, Object> flutterCodeResponse = ollamaService.generateResponse(flutterPrompt);
//            
//            // Merge the responses
//            aiResponse.put("flutterFiles", flutterCodeResponse.get("flutterFiles"));
//
//            // 🔥 NEW: Build the ZIP
//            String zipPath = flutterService.generateFullProject(aiResponse);
//
//            result.put("downloadUrl", zipPath);
//            return result;
//
//        } catch (Exception e) {
//            result.put("status", "failed");
//            result.put("error", e.getMessage());
//        }
//
//        return result;
//    }
    
    public String buildFlutterPrompt(Map<String, Object> schemaData) {
        return "Based on this Database Schema: " + schemaData.toString() + """
        
        Generate the Flutter code for my project. 
        Use the following architecture:
        1. Models: Standard Dart classes with fromJson/toJson.
        2. Services: Use supabase_flutter to perform CRUD.
        3. Controllers: Use GetX (or your chosen library) to manage state.
        4. Screens: Beautiful UI using Material 3.

        Output ONLY a JSON array of files:
        {
          "flutterFiles": [
            { "path": "lib/data/models/item_model.dart", "content": "..." },
            { "path": "lib/data/services/item_service.dart", "content": "..." },
            { "path": "lib/logic/controllers/item_controller.dart", "content": "..." },
            { "path": "lib/presentation/screens/home_screen.dart", "content": "..." }
          ]
        }
        """;
    }
    
    public String buildPrompt(String userInput) {
        return """
    You are an AI backend system that generates database schemas for Supabase (PostgreSQL).

    Your task:
    Convert ANY user requirement into a clean database schema.

    Rules:
    1. Output ONLY valid JSON (no explanation, no extra text)
    2. Use PostgreSQL data types (uuid, text, timestamp, boolean, integer)
    3. Always design proper relational tables based on the requirement
    4. If authentication (login/registration) is mentioned:
       - Create a "users" table
       - Include email (unique) and password fields
    5. Always include:
       - "id" as UUID primary key
       - "created_at" as timestamp with default now()
    6. Do NOT create unnecessary tables
    7. Do NOT create separate authentication tables
    8. If project name is not provided, generate a meaningful name
    9. Remember these tables and column are used in production level applications

    Output format:
    {
      "projectName": "",
      "tables": [
        {
          "name": "",
          "columns": [
            {"name": "", "type": "", "constraints": ""}
          ]
        }
      ]
    }

    User Requirement:
    """ + userInput;
    }
}

