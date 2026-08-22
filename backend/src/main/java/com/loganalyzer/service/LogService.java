package com.loganalyzer.service;

import com.loganalyzer.entity.LogUpload;
import com.loganalyzer.entity.ParsedLog;
import com.loganalyzer.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface LogService {
    LogUpload uploadLogFile(MultipartFile file, User user) throws IOException;
    Page<ParsedLog> getLogs(User user, UUID uploadId, String logLevel, String search, String startDateStr, String endDateStr, Pageable pageable);
    List<LogUpload> getUploads(User user);
    LogUpload getUpload(UUID uploadId);
    Map<String, Object> getDashboardStats(User user);
}
