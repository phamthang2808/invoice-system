package com.accounting.services;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.accounting.repositories.CompanyRepository;
import com.accounting.repositories.DocumentRepository;
import com.accounting.repositories.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final DocumentRepository documentRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    /**
     * Get dashboard statistics for a user
     */
    public Map<String, Object> getDashboardStats(Long userId) {
        Map<String, Object> stats = new HashMap<>();

        try {
            // Get document count for user
            long documentCount = documentRepository.countByUploadedByIdAndActiveTrue(userId);
            stats.put("totalDocuments", documentCount);

            // Get pending documents
            long pendingDocs = documentRepository.countByUploadedByIdAndActiveTrue(userId);
            stats.put("pendingDocuments", pendingDocs);

            // Get completed documents (would need status field check)
            long completedDocs = 0;
            stats.put("completedDocuments", completedDocs);

            // Get failed documents
            long failedDocs = 0;
            stats.put("failedDocuments", failedDocs);

            // Get company count
            long companyCount = companyRepository.countByActiveTrue();
            stats.put("totalCompanies", companyCount);

            // Get active users count
            long activeUsers = userRepository.countByIsActiveTrue();
            stats.put("totalUsers", activeUsers);

            // Calculate success rate (default 0 if no documents)
            double successRate = documentCount > 0 ? ((double) completedDocs / documentCount) * 100 : 0;
            stats.put("successRate", successRate);

            // Add timestamp
            stats.put("timestamp", System.currentTimeMillis());

            log.info("Dashboard stats retrieved for user: {}", userId);
        } catch (Exception e) {
            log.error("Error retrieving dashboard stats", e);
            throw new RuntimeException("Error retrieving dashboard stats: " + e.getMessage());
        }

        return stats;
    }

    /**
     * Get dashboard summary
     */
    public Map<String, Object> getSummary(Long userId) {
        Map<String, Object> summary = new HashMap<>();

        try {
            // Get user's recent documents
            var recentDocuments = documentRepository.findByUploadedByIdAndActiveTrue(userId)
                    .stream()
                    .limit(5)
                    .map(doc -> Map.of(
                            "id", doc.getId(),
                            "fileName", doc.getFileName(),
                            "uploadedAt", doc.getUploadedAt(),
                            "status", doc.getStatus() != null ? doc.getStatus() : "PENDING"
                    ))
                    .toList();

            summary.put("recentDocuments", recentDocuments);
            summary.put("documentCount", recentDocuments.size());

            log.info("Dashboard summary retrieved for user: {}", userId);
        } catch (Exception e) {
            log.error("Error retrieving dashboard summary", e);
            throw new RuntimeException("Error retrieving dashboard summary: " + e.getMessage());
        }

        return summary;
    }
}
