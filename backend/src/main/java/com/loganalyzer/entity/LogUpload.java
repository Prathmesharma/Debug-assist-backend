package com.loganalyzer.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "log_uploads")
public class LogUpload {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String filename;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(nullable = false, length = 20)
    private String status; // PROCESSING, COMPLETED, FAILED

    @Column(name = "record_count")
    private Integer recordCount;

    @Column(name = "uploaded_at", updatable = false)
    private Instant uploadedAt;

    public LogUpload() {
    }

    public LogUpload(User user, String filename, Long fileSize, String status, Integer recordCount) {
        this.user = user;
        this.filename = filename;
        this.fileSize = fileSize;
        this.status = status;
        this.recordCount = recordCount;
    }

    @PrePersist
    protected void onCreate() {
        this.uploadedAt = Instant.now();
        if (this.recordCount == null) {
            this.recordCount = 0;
        }
    }

    // Getters and Setters
    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getRecordCount() {
        return recordCount;
    }

    public void setRecordCount(Integer recordCount) {
        this.recordCount = recordCount;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(Instant uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    // Custom Builder
    public static LogUploadBuilder builder() {
        return new LogUploadBuilder();
    }

    public static class LogUploadBuilder {
        private User user;
        private String filename;
        private Long fileSize;
        private String status;
        private Integer recordCount;

        public LogUploadBuilder user(User user) {
            this.user = user;
            return this;
        }

        public LogUploadBuilder filename(String filename) {
            this.filename = filename;
            return this;
        }

        public LogUploadBuilder fileSize(Long fileSize) {
            this.fileSize = fileSize;
            return this;
        }

        public LogUploadBuilder status(String status) {
            this.status = status;
            return this;
        }

        public LogUploadBuilder recordCount(Integer recordCount) {
            this.recordCount = recordCount;
            return this;
        }

        public LogUpload build() {
            return new LogUpload(user, filename, fileSize, status, recordCount);
        }
    }
}
