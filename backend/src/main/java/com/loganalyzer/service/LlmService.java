package com.loganalyzer.service;

import com.loganalyzer.entity.ParsedLog;
import java.util.List;

public interface LlmService {
    String explainException(String message, String stackTrace);
    String summarizeLogUpload(List<ParsedLog> logs);
}
