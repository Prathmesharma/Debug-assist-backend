package com.loganalyzer.service;

import com.loganalyzer.entity.LogUpload;
import com.loganalyzer.entity.ParsedLog;
import com.loganalyzer.entity.User;
import com.loganalyzer.repository.LogUploadRepository;
import com.loganalyzer.repository.ParsedLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class LogServiceImpl implements LogService {

    private final LogUploadRepository logUploadRepository;
    private final ParsedLogRepository parsedLogRepository;

    // Common Log Formats
    // 1. Spring Boot: 2026-08-06 00:04:45.123  INFO 12345 --- [main] c.l.Controller : Message
    private static final Pattern SPRING_PATTERN = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{3})?)\\s+([A-Z]+)\\s+\\d+\\s+---\\s+\\[([^\\]]+)\\]\\s+(\\S+)\\s+:\\s+(.*)$"
    );

    // 2. Simple Bracketed: 2026-08-06 00:04:45 [INFO] [AuthModule] User logged in
    private static final Pattern SIMPLE_PATTERN = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{3})?)\\s+\\[([A-Z]+)\\]\\s+\\[([^\\]]+)\\]\\s+(.*)$"
    );

    // 3. Fallback level format: 2026-08-06 00:04:45 INFO module - message
    private static final Pattern FALLBACK_PATTERN = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}(?:\\.\\d{3})?)\\s+([A-Z]+)\\s+(\\S+)\\s+-\\s+(.*)$"
    );

    // General timestamp detection to find start of log line
    private static final Pattern TIMESTAMP_DETECTION = Pattern.compile(
            "^\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}"
    );

    // Exception type detection in stack traces
    private static final Pattern EXCEPTION_PATTERN = Pattern.compile(
            "([a-zA-Z0-9.]+Exception|Error):?\\s*(.*)"
    );

    public LogServiceImpl(LogUploadRepository logUploadRepository, ParsedLogRepository parsedLogRepository) {
        this.logUploadRepository = logUploadRepository;
        this.parsedLogRepository = parsedLogRepository;
    }

    @Override
    @Transactional
    public LogUpload uploadLogFile(MultipartFile file, User user) throws IOException {
        String filename = file.getOriginalFilename();
        long size = file.getSize();

        // Create log upload entry
        LogUpload upload = LogUpload.builder()
                .user(user)
                .filename(filename)
                .fileSize(size)
                .status("PROCESSING")
                .recordCount(0)
                .build();

        final LogUpload savedUpload = logUploadRepository.save(upload);

        // Parse synchronously to stay within Spring transaction context
        byte[] fileBytes = file.getBytes();
        try {
            parseLogFileContent(fileBytes, filename, savedUpload);
        } catch (Exception e) {
            savedUpload.setStatus("FAILED");
            logUploadRepository.save(savedUpload);
        }

        return savedUpload;
    }

    private void parseLogFileContent(byte[] fileBytes, String filename, LogUpload upload) {
        List<ParsedLog> logBuffer = new ArrayList<>();
        int count = 0;

        try {
            if (filename != null && filename.endsWith(".zip")) {
                // Handle ZIP
                try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(fileBytes))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null) {
                        if (!entry.isDirectory() && (entry.getName().endsWith(".log") || entry.getName().endsWith(".txt") || entry.getName().endsWith(".json") || entry.getName().endsWith(".csv"))) {
                            // Extract bytes
                            ByteArrayOutputStream bos = new ByteArrayOutputStream();
                            byte[] buffer = new byte[1024];
                            int len;
                            while ((len = zis.read(buffer)) > 0) {
                                bos.write(buffer, 0, len);
                            }
                            count += parseTextStream(new ByteArrayInputStream(bos.toByteArray()), upload, logBuffer);
                        }
                    }
                }
            } else {
                // Direct parsing
                count = parseTextStream(new ByteArrayInputStream(fileBytes), upload, logBuffer);
            }

            // Save remaining buffer
            if (!logBuffer.isEmpty()) {
                parsedLogRepository.saveAll(logBuffer);
            }

            upload.setStatus("COMPLETED");
            upload.setRecordCount(count);
            logUploadRepository.save(upload);

        } catch (Exception e) {
            upload.setStatus("FAILED");
            logUploadRepository.save(upload);
        }
    }

    private int parseTextStream(InputStream is, LogUpload upload, List<ParsedLog> logBuffer) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        String line;
        ParsedLog currentLog = null;
        int parsedLinesCount = 0;

        while ((line = reader.readLine()) != null) {
            if (line.trim().isEmpty()) continue;

            // Check if this line starts a new log entry
            if (TIMESTAMP_DETECTION.matcher(line).find()) {
                // Save previous log entry first
                if (currentLog != null) {
                    logBuffer.add(currentLog);
                    parsedLinesCount++;
                    if (logBuffer.size() >= 500) {
                        parsedLogRepository.saveAll(logBuffer);
                        logBuffer.clear();
                    }
                }

                currentLog = parseSingleLine(line, upload);
            } else {
                // It is a multi-line continuation (stack trace or message body)
                if (currentLog != null) {
                    if (line.trim().startsWith("at ") || line.trim().startsWith("...") || line.contains("Exception")) {
                        // Stack Trace
                        String existingTrace = currentLog.getStackTrace() != null ? currentLog.getStackTrace() + "\n" : "";
                        currentLog.setStackTrace(existingTrace + line);

                        // If we haven't identified the exception type yet
                        if (currentLog.getExceptionType() == null) {
                            Matcher exceptionMatcher = EXCEPTION_PATTERN.matcher(line);
                            if (exceptionMatcher.find()) {
                                currentLog.setExceptionType(exceptionMatcher.group(1));
                            }
                        }
                    } else {
                        // Multi-line Message append
                        currentLog.setMessage(currentLog.getMessage() + "\n" + line);
                    }
                }
            }
        }

        // Add last log entry
        if (currentLog != null) {
            logBuffer.add(currentLog);
            parsedLinesCount++;
        }

        return parsedLinesCount;
    }

    private ParsedLog parseSingleLine(String line, LogUpload upload) {
        // Try SPRING format
        Matcher matcher = SPRING_PATTERN.matcher(line);
        if (matcher.matches()) {
            return buildParsedLog(upload, matcher.group(1), matcher.group(2), matcher.group(4), matcher.group(5));
        }

        // Try SIMPLE format
        matcher = SIMPLE_PATTERN.matcher(line);
        if (matcher.matches()) {
            return buildParsedLog(upload, matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        }

        // Try FALLBACK format
        matcher = FALLBACK_PATTERN.matcher(line);
        if (matcher.matches()) {
            return buildParsedLog(upload, matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        }

        // absolute fallback: extract timestamp, guess level, message is the rest
        String timestampStr = line.substring(0, 19);
        String level = "INFO";
        String upperLine = line.toUpperCase();
        if (upperLine.contains("ERROR") || upperLine.contains("SEVERE")) level = "ERROR";
        else if (upperLine.contains("WARN")) level = "WARN";
        else if (upperLine.contains("DEBUG")) level = "DEBUG";

        return buildParsedLog(upload, timestampStr, level, "SYSTEM", line.substring(19).trim());
    }

    private ParsedLog buildParsedLog(LogUpload upload, String timestampStr, String level, String module, String message) {
        Instant timestamp = parseTimestamp(timestampStr);

        // Check message for request ID (simple pattern check like request-id=XYZ or rid:XYZ)
        String requestId = null;
        Pattern ridPattern = Pattern.compile("(?:request[-_]?id|rid)[:=]([a-zA-Z0-9\\-_]+)", Pattern.CASE_INSENSITIVE);
        Matcher ridMatcher = ridPattern.matcher(message);
        if (ridMatcher.find()) {
            requestId = ridMatcher.group(1);
        }

        // Check if message itself is an exception start
        String exceptionType = null;
        if ("ERROR".equals(level.toUpperCase()) || "WARN".equals(level.toUpperCase())) {
            Matcher exceptionMatcher = EXCEPTION_PATTERN.matcher(message);
            if (exceptionMatcher.find()) {
                exceptionType = exceptionMatcher.group(1);
            }
        }

        return ParsedLog.builder()
                .upload(upload)
                .timestamp(timestamp)
                .logLevel(level.toUpperCase())
                .module(module)
                .message(message)
                .exceptionType(exceptionType)
                .requestId(requestId)
                .build();
    }

    private Instant parseTimestamp(String timestampStr) {
        // Try multiple standard formatters
        String[] patterns = {
                "yyyy-MM-dd HH:mm:ss.SSS",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
        };

        for (String pattern : patterns) {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern).withZone(ZoneId.systemDefault());
                if (pattern.contains("'Z'")) {
                    return Instant.parse(timestampStr);
                }
                if (pattern.contains(".SSS")) {
                    LocalDateTime ldt = LocalDateTime.parse(timestampStr, formatter);
                    return ldt.atZone(ZoneId.systemDefault()).toInstant();
                } else {
                    LocalDateTime ldt = LocalDateTime.parse(timestampStr, formatter);
                    return ldt.atZone(ZoneId.systemDefault()).toInstant();
                }
            } catch (DateTimeParseException | IllegalArgumentException e) {
                // Continue to next format
            }
        }
        // Final fallback
        return Instant.now();
    }

    @Override
    public Page<ParsedLog> getLogs(User user, UUID uploadId, String logLevel, String search, String startDateStr, String endDateStr, Pageable pageable) {
        Instant startDate = null;
        Instant endDate = null;

        try {
            if (startDateStr != null && !startDateStr.isEmpty()) {
                startDate = Instant.parse(startDateStr);
            }
            if (endDateStr != null && !endDateStr.isEmpty()) {
                endDate = Instant.parse(endDateStr);
            }
        } catch (DateTimeParseException e) {
            // keep nulls
        }

        String searchPattern = (search == null || search.isEmpty()) ? null : search;
        String level = (logLevel == null || logLevel.isEmpty() || logLevel.equalsIgnoreCase("ALL")) ? null : logLevel;

        return parsedLogRepository.findLogsWithFilters(
                user.getId(),
                uploadId,
                level,
                searchPattern,
                startDate,
                endDate,
                pageable
        );
    }

    @Override
    public List<LogUpload> getUploads(User user) {
        return logUploadRepository.findByUserOrderByUploadedAtDesc(user);
    }

    @Override
    public LogUpload getUpload(UUID uploadId) {
        return logUploadRepository.findById(uploadId).orElse(null);
    }

    @Override
    public Map<String, Object> getDashboardStats(User user) {
        Map<String, Object> stats = new HashMap<>();

        // Total count
        long totalUploads = logUploadRepository.findByUserOrderByUploadedAtDesc(user).size();
        long totalErrors = parsedLogRepository.countByUploadUserAndLogLevel(user, "ERROR");
        long totalWarnings = parsedLogRepository.countByUploadUserAndLogLevel(user, "WARN");
        long totalLogsParsed = parsedLogRepository.countByLogLevelForUser(user.getId()).stream()
                .mapToLong(row -> (Long) row[1])
                .sum();

        stats.put("totalUploads", totalUploads);
        stats.put("totalErrors", totalErrors);
        stats.put("totalWarnings", totalWarnings);
        stats.put("totalLogsParsed", totalLogsParsed);

        // Chart 1: Log Level Distribution
        List<Object[]> levelCounts = parsedLogRepository.countByLogLevelForUser(user.getId());
        List<Map<String, Object>> levelStatsList = new ArrayList<>();
        for (Object[] row : levelCounts) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", row[0]);
            item.put("value", row[1]);
            levelStatsList.add(item);
        }
        stats.put("levelDistribution", levelStatsList);

        // Chart 2: Top Error Modules
        List<Object[]> moduleCounts = parsedLogRepository.countErrorsByModuleForUser(user.getId(), Pageable.ofSize(5));
        List<Map<String, Object>> moduleStatsList = new ArrayList<>();
        for (Object[] row : moduleCounts) {
            Map<String, Object> item = new HashMap<>();
            item.put("module", row[0]);
            item.put("errors", row[1]);
            moduleStatsList.add(item);
        }
        stats.put("errorModules", moduleStatsList);

        return stats;
    }
}
