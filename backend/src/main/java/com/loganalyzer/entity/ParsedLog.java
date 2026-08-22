package com.loganalyzer.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parsed_logs")
public class ParsedLog {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "upload_id", nullable = false)
    private LogUpload upload;

    @Column(name = "timestamp")
    private Instant timestamp;

    @Column(name = "log_level", nullable = false, length = 10)
    private String logLevel;

    @Column(length = 100)
    private String module;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "exception_type")
    private String exceptionType;

    @Column(name = "stack_trace", columnDefinition = "TEXT")
    private String stackTrace;

    @Column(name = "request_id", length = 100)
    private String requestId;

    public ParsedLog() {
    }

    public ParsedLog(LogUpload upload, Instant timestamp, String logLevel, String module, String message, String exceptionType, String stackTrace, String requestId) {
        this.upload = upload;
        this.timestamp = timestamp;
        this.logLevel = logLevel;
        this.module = module;
        this.message = message;
        this.exceptionType = exceptionType;
        this.stackTrace = stackTrace;
        this.requestId = requestId;
    }

    // Getters and Setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public LogUpload getUpload() {
        return upload;
    }

    public void setUpload(LogUpload upload) {
        this.upload = upload;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getLogLevel() {
        return logLevel;
    }

    public void setLogLevel(String logLevel) {
        this.logLevel = logLevel;
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getExceptionType() {
        return exceptionType;
    }

    public void setExceptionType(String exceptionType) {
        this.exceptionType = exceptionType;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    // Custom Builder
    public static ParsedLogBuilder builder() {
        return new ParsedLogBuilder();
    }

    public static class ParsedLogBuilder {
        private LogUpload upload;
        private Instant timestamp;
        private String logLevel;
        private String module;
        private String message;
        private String exceptionType;
        private String stackTrace;
        private String requestId;

        public ParsedLogBuilder upload(LogUpload upload) {
            this.upload = upload;
            return this;
        }

        public ParsedLogBuilder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public ParsedLogBuilder logLevel(String logLevel) {
            this.logLevel = logLevel;
            return this;
        }

        public ParsedLogBuilder module(String module) {
            this.module = module;
            return this;
        }

        public ParsedLogBuilder message(String message) {
            this.message = message;
            return this;
        }

        public ParsedLogBuilder exceptionType(String exceptionType) {
            this.exceptionType = exceptionType;
            return this;
        }

        public ParsedLogBuilder stackTrace(String stackTrace) {
            this.stackTrace = stackTrace;
            return this;
        }

        public ParsedLogBuilder requestId(String requestId) {
            this.requestId = requestId;
            return this;
        }

        public ParsedLog build() {
            return new ParsedLog(upload, timestamp, logLevel, module, message, exceptionType, stackTrace, requestId);
        }
    }
}
