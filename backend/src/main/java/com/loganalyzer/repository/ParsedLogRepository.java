package com.loganalyzer.repository;

import com.loganalyzer.entity.ParsedLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface ParsedLogRepository extends JpaRepository<ParsedLog, UUID> {

    @Query(value = "SELECT pl.* FROM parsed_logs pl " +
           "JOIN log_uploads lu ON pl.upload_id = lu.id " +
           "WHERE lu.user_id = CAST(:userId AS uuid) " +
           "AND (:uploadId IS NULL OR pl.upload_id = CAST(:uploadId AS uuid)) " +
           "AND (:logLevel IS NULL OR pl.log_level = CAST(:logLevel AS varchar)) " +
           "AND (:search IS NULL OR LOWER(CAST(pl.message AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%')) " +
           "     OR LOWER(CAST(pl.module AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%')) " +
           "     OR LOWER(CAST(pl.exception_type AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%'))) " +
           "AND (CAST(:startDate AS timestamp) IS NULL OR pl.timestamp >= CAST(:startDate AS timestamp)) " +
           "AND (CAST(:endDate AS timestamp) IS NULL OR pl.timestamp <= CAST(:endDate AS timestamp))",
           countQuery = "SELECT COUNT(*) FROM parsed_logs pl " +
           "JOIN log_uploads lu ON pl.upload_id = lu.id " +
           "WHERE lu.user_id = CAST(:userId AS uuid) " +
           "AND (:uploadId IS NULL OR pl.upload_id = CAST(:uploadId AS uuid)) " +
           "AND (:logLevel IS NULL OR pl.log_level = CAST(:logLevel AS varchar)) " +
           "AND (:search IS NULL OR LOWER(CAST(pl.message AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%')) " +
           "     OR LOWER(CAST(pl.module AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%')) " +
           "     OR LOWER(CAST(pl.exception_type AS text)) LIKE LOWER(CONCAT('%', CAST(:search AS text), '%'))) " +
           "AND (CAST(:startDate AS timestamp) IS NULL OR pl.timestamp >= CAST(:startDate AS timestamp)) " +
           "AND (CAST(:endDate AS timestamp) IS NULL OR pl.timestamp <= CAST(:endDate AS timestamp))",
           nativeQuery = true)
    Page<ParsedLog> findLogsWithFilters(
            @Param("userId") UUID userId,
            @Param("uploadId") UUID uploadId,
            @Param("logLevel") String logLevel,
            @Param("search") String search,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("SELECT pl.logLevel, COUNT(pl) FROM ParsedLog pl WHERE pl.upload.user.id = :userId GROUP BY pl.logLevel")
    List<Object[]> countByLogLevelForUser(@Param("userId") UUID userId);

    @Query("SELECT pl.logLevel, COUNT(pl) FROM ParsedLog pl WHERE pl.upload.id = :uploadId GROUP BY pl.logLevel")
    List<Object[]> countByLogLevelForUpload(@Param("uploadId") UUID uploadId);

    @Query("SELECT pl.module, COUNT(pl) FROM ParsedLog pl WHERE pl.upload.user.id = :userId AND pl.logLevel = 'ERROR' GROUP BY pl.module ORDER BY COUNT(pl) DESC")
    List<Object[]> countErrorsByModuleForUser(@Param("userId") UUID userId, Pageable pageable);

    long countByUploadUserAndLogLevel(com.loganalyzer.entity.User user, String logLevel);
}
