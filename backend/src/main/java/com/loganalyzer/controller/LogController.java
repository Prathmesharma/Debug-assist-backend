package com.loganalyzer.controller;

import com.loganalyzer.entity.LogUpload;
import com.loganalyzer.entity.ParsedLog;
import com.loganalyzer.entity.User;
import com.loganalyzer.repository.UserRepository;
import com.loganalyzer.security.UserPrincipal;
import com.loganalyzer.service.LogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/logs")
public class LogController {

    private final LogService logService;
    private final UserRepository userRepository;

    public LogController(LogService logService, UserRepository userRepository) {
        this.logService = logService;
        this.userRepository = userRepository;
    }

    @PostMapping("/upload")
    public ResponseEntity<LogUpload> uploadLog(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal currentUser) {
        try {
            User user = userRepository.findById(currentUser.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));

            LogUpload upload = logService.uploadLogFile(file, user);
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(upload);
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/uploads")
    public ResponseEntity<List<LogUpload>> getUploads(@AuthenticationPrincipal UserPrincipal currentUser) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));

        List<LogUpload> uploads = logService.getUploads(user);
        return ResponseEntity.ok(uploads);
    }

    @GetMapping("/uploads/{id}")
    public ResponseEntity<LogUpload> getUpload(@PathVariable("id") UUID id) {
        LogUpload upload = logService.getUpload(id);
        if (upload == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(upload);
    }

    @GetMapping
    public ResponseEntity<Page<ParsedLog>> queryLogs(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(value = "uploadId", required = false) UUID uploadId,
            @RequestParam(value = "logLevel", required = false) String logLevel,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "100") int size,
            @RequestParam(value = "sortBy", defaultValue = "timestamp") String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "DESC") String sortDir) {

        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));

        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        Page<ParsedLog> logs = logService.getLogs(
                user, uploadId, logLevel, search, startDate, endDate, pageable
        );

        return ResponseEntity.ok(logs);
    }

    @GetMapping("/dashboard-stats")
    public ResponseEntity<Map<String, Object>> getDashboardStats(@AuthenticationPrincipal UserPrincipal currentUser) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found"));

        Map<String, Object> stats = logService.getDashboardStats(user);
        return ResponseEntity.ok(stats);
    }
}
