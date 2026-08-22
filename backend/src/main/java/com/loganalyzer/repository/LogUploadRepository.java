package com.loganalyzer.repository;

import com.loganalyzer.entity.LogUpload;
import com.loganalyzer.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LogUploadRepository extends JpaRepository<LogUpload, UUID> {
    List<LogUpload> findByUserOrderByUploadedAtDesc(User user);
    Page<LogUpload> findByUser(User user, Pageable pageable);
}
