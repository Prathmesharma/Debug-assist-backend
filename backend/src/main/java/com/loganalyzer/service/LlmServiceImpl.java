package com.loganalyzer.service;

import com.loganalyzer.entity.ParsedLog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class LlmServiceImpl implements LlmService {

    private final RestTemplate restTemplate;

    @Value("${llm.provider:gemini}")
    private String llmProvider;

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    @Value("${gemini.api.url}")
    private String geminiApiUrl;

    @Value("${ollama.api.url}")
    private String ollamaApiUrl;

    @Value("${ollama.model:llama3}")
    private String ollamaModel;

    public LlmServiceImpl(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public String explainException(String message, String stackTrace) {
        String cleanStackTrace = stackTrace != null ? stackTrace : "No stack trace available.";

        String prompt = "You are a Senior Full Stack Debugging Assistant (Debug Assist).\n" +
                "Analyze this application exception log and provide a detailed analysis in clean Markdown.\n\n" +
                "LOG MESSAGE:\n" +
                message + "\n\n" +
                "STACK TRACE:\n" +
                cleanStackTrace + "\n\n" +
                "Format your response exactly with the following markdown headers:\n" +
                "### 1. Exception Explanation\n" +
                "(Explain what this exception is in developer-friendly terms)\n" +
                "### 2. Root Cause Analysis\n" +
                "(Explain what specifically triggered this failure based on the log detail)\n" +
                "### 3. Suggested Fixes\n" +
                "(Provide step-by-step guidance and code changes showing how to fix this issue)";

        return callLlm(prompt);
    }

    @Override
    public String summarizeLogUpload(List<ParsedLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return "### Log Summary\nNo log entries found for summary.";
        }

        StringBuilder logsSummaryBuilder = new StringBuilder();
        int limit = Math.min(logs.size(), 30); // Limit context size
        for (int i = 0; i < limit; i++) {
            ParsedLog log = logs.get(i);
            logsSummaryBuilder.append(String.format("- [%s] [%s] %s %s\n",
                    log.getTimestamp(),
                    log.getLogLevel(),
                    log.getModule() != null ? log.getModule() : "",
                    log.getMessage()
            ));
        }

        String prompt = "You are an AI Site Reliability Engineer.\n" +
                "Analyze the following list of application error/warning logs and provide a summary in clean Markdown.\n\n" +
                "ERROR LOG SAMPLES:\n" +
                logsSummaryBuilder.toString() + "\n\n" +
                "Format your response exactly with the following markdown headers:\n" +
                "### 1. System Health Summary\n" +
                "(High-level status of the logs analyzed)\n" +
                "### 2. Primary Anomalies & Top Exceptions\n" +
                "(Identify the most critical errors and recurring warnings)\n" +
                "### 3. Recommendations & Debugging Guidance\n" +
                "(Provide concrete steps to stabilize the system)";

        return callLlm(prompt);
    }

    private String callLlm(String prompt) {
        if ("gemini".equalsIgnoreCase(llmProvider)) {
            return callGemini(prompt);
        } else if ("ollama".equalsIgnoreCase(llmProvider)) {
            return callOllama(prompt);
        } else {
            return "### Error\nInvalid LLM Provider configured: " + llmProvider;
        }
    }

    private String callGemini(String prompt) {
        if (geminiApiKey == null || geminiApiKey.trim().isEmpty()) {
            return "### ⚠️ Gemini API Key Missing\n" +
                    "Google Gemini API is selected but your API key is not configured in `application.properties`.\n\n" +
                    "**To fix this:**\n" +
                    "1. Get a free API Key from [Google AI Studio](https://aistudio.google.com/)\n" +
                    "2. Add it to `backend/src/main/resources/application.properties`:\n" +
                    "   `gemini.api.key=YOUR_KEY`\n" +
                    "3. Restart the Spring Boot application.\n\n" +
                    "*Alternative: Set `llm.provider=ollama` in `application.properties` to run free local LLMs offline.*";
        }

        String url = geminiApiUrl + "?key=" + geminiApiKey;

        try {
            // Build Gemini Request Payload
            Map<String, Object> textPart = Map.of("text", prompt);
            Map<String, Object> parts = Map.of("parts", List.of(textPart));
            Map<String, Object> content = Map.of("contents", List.of(parts));

            // REST Post Call
            Map<String, Object> response = restTemplate.postForObject(url, content, Map.class);
            if (response != null && response.containsKey("candidates")) {
                List<?> candidates = (List<?>) response.get("candidates");
                if (!candidates.isEmpty()) {
                    Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
                    Map<?, ?> contentObj = (Map<?, ?>) candidate.get("content");
                    List<?> partsList = (List<?>) contentObj.get("parts");
                    if (!partsList.isEmpty()) {
                        Map<?, ?> part = (Map<?, ?>) partsList.get(0);
                        return (String) part.get("text");
                    }
                }
            }
            return "### Error\nFailed to extract explanation from Google Gemini response.";

        } catch (Exception e) {
            return "### ❌ Gemini API Error\n" +
                    "An error occurred while connecting to the Gemini API:\n\n" +
                    "`" + e.getMessage() + "`\n\n" +
                    "Please verify your API key, network connection, or try again later.";
        }
    }

    private String callOllama(String prompt) {
        try {
            // Build Ollama Request Payload
            Map<String, Object> request = Map.of(
                    "model", ollamaModel,
                    "prompt", prompt,
                    "stream", false
            );

            // REST Post Call
            Map<String, Object> response = restTemplate.postForObject(ollamaApiUrl, request, Map.class);
            if (response != null && response.containsKey("response")) {
                return (String) response.get("response");
            }
            return "### Error\nFailed to extract explanation from Ollama response.";

        } catch (Exception e) {
            return "### 🔌 Ollama Connection Offline\n" +
                    "Could not connect to Ollama at `" + ollamaApiUrl + "`.\n\n" +
                    "**To resolve this:**\n" +
                    "1. Install [Ollama](https://ollama.com) on your Windows 11 machine.\n" +
                    "2. Run Ollama in your command line:\n" +
                    "   `ollama run llama3` (or any other lightweight model like `phi3` or `gemma`)\n" +
                    "3. Make sure the model matches the configured model in your properties: `ollama.model=llama3`\n\n" +
                    "*Alternative: Set `llm.provider=gemini` and configure a free developer key to use Gemini.*";
        }
    }
}
