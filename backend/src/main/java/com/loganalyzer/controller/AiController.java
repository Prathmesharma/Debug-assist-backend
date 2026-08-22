package com.loganalyzer.controller;

import com.loganalyzer.entity.LogUpload;
import com.loganalyzer.entity.ParsedLog;
import com.loganalyzer.entity.User;
import com.loganalyzer.repository.LogUploadRepository;
import com.loganalyzer.repository.ParsedLogRepository;
import com.loganalyzer.security.UserPrincipal;
import com.loganalyzer.service.LlmService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final LlmService llmService;
    private final ParsedLogRepository parsedLogRepository;
    private final LogUploadRepository logUploadRepository;

    public AiController(LlmService llmService,
                        ParsedLogRepository parsedLogRepository,
                        LogUploadRepository logUploadRepository) {
        this.llmService = llmService;
        this.parsedLogRepository = parsedLogRepository;
        this.logUploadRepository = logUploadRepository;
    }

    @GetMapping("/explain-log/{logId}")
    public ResponseEntity<Map<String, String>> explainException(
            @PathVariable("logId") UUID logId,
            @AuthenticationPrincipal UserPrincipal currentUser) {

        ParsedLog log = parsedLogRepository.findById(logId)
                .orElseThrow(() -> new IllegalArgumentException("Log entry not found"));

        // Validate Ownership
        if (!log.getUpload().getUser().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        String explanation = llmService.explainException(log.getMessage(), log.getStackTrace());
        return ResponseEntity.ok(Map.of("explanation", explanation));
    }

    @GetMapping("/summarize-upload/{uploadId}")
    public ResponseEntity<Map<String, String>> summarizeUpload(
            @PathVariable("uploadId") UUID uploadId,
            @AuthenticationPrincipal UserPrincipal currentUser) {

        LogUpload upload = logUploadRepository.findById(uploadId)
                .orElseThrow(() -> new IllegalArgumentException("Log upload session not found"));

        // Validate Ownership
        if (!upload.getUser().getId().equals(currentUser.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        // Fetch up to 30 errors/warnings to summarize
        Pageable limit = PageRequest.of(0, 30);
        PageRequest pageRequest = PageRequest.of(0, 30);
        List<ParsedLog> errorLogs = parsedLogRepository.findLogsWithFilters(
                currentUser.getId(),
                uploadId,
                null, // level filter (null retrieves errors/warns if we check levels, but let's query all levels to give SRE a general view)
                null,
                null,
                null,
                pageRequest
        ).getContent();

        String summary = llmService.summarizeLogUpload(errorLogs);
        return ResponseEntity.ok(Map.of("summary", summary));
    }
}
