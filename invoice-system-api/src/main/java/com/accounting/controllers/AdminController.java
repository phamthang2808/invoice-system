package com.accounting.controllers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.accounting.components.LocalizationUtils;
import com.accounting.models.dto.AuditLogDTO;
import com.accounting.models.request.CreateUserRequest;
import com.accounting.models.response.ApiResponse;
import com.accounting.models.response.UserResponse;
import com.accounting.services.AuditLogService;
import com.accounting.services.UserService;
import com.accounting.utils.MessageKeys;
import com.accounting.utils.UserUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class AdminController {

    private final UserService userService;
    private final AuditLogService auditLogService;
    private final LocalizationUtils localizationUtils;
    private final UserUtils userUtils;

    /**
     * Get all users
     */
    @GetMapping("/users")
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        List<UserResponse> users = userService.getAllUsers();
        String message = localizationUtils.getLocalizedMessage(MessageKeys.SUCCESS);
        return ResponseEntity.ok(ApiResponse.success(message, users));
    }

    /**
     * Get user by ID
     */
    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable Long userId) {
        UserResponse user = userService.getUserById(userId);
        String message = localizationUtils.getLocalizedMessage(MessageKeys.SUCCESS);
        return ResponseEntity.ok(ApiResponse.success(message, user));
    }

    /**
     * Create new user (Admin only)
     */
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@RequestBody CreateUserRequest request) {
        log.info("Creating new user: {}", request.getEmail());
        UserResponse user = userService.createUser(request);
        auditLogService.logAction(
            userUtils.getCurrentUserId(),
            userUtils.getCurrentUserEmail(),
            "create_user",
            "",
            "Created user: " + request.getEmail(),
            "success"
        );
        return ResponseEntity.ok(ApiResponse.success("User created successfully", user));
    }

    /**
     * Update user role
     */
    @PutMapping("/users/{userId}/role")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserRole(
            @PathVariable Long userId,
            @RequestBody Map<String, String> request) {
        String roleId = request.get("roleId");
        log.info("Updating user {} role to {}", userId, roleId);
        UserResponse user = userService.updateUserRole(userId, Long.parseLong(roleId));
        auditLogService.logAction(
            userUtils.getCurrentUserId(),
            userUtils.getCurrentUserEmail(),
            "update_user_role",
            "",
            "Updated user " + userId + " role to " + roleId,
            "success"
        );
        return ResponseEntity.ok(ApiResponse.success("User role updated successfully", user));
    }

    /**
     * Enable/Disable user
     */
    @PutMapping("/users/{userId}/status")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long userId,
            @RequestBody Map<String, Boolean> request) {
        Boolean isActive = request.get("isActive");
        log.info("Updating user {} status to {}", userId, isActive);
        UserResponse user = userService.updateUserStatus(userId, isActive);
        auditLogService.logAction(
            userUtils.getCurrentUserId(),
            userUtils.getCurrentUserEmail(),
            "update_user_status",
            "",
            "Updated user " + userId + " status to " + isActive,
            "success"
        );
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", user));
    }

    /**
     * Reset user password
     */
    @PostMapping("/users/{userId}/reset-password")
    public ResponseEntity<ApiResponse<Map<String, String>>> resetPassword(
            @PathVariable Long userId,
            @RequestBody Map<String, String> request) {
        String newPassword = request.get("password");
        log.info("Resetting password for user {}", userId);
        userService.resetUserPassword(userId, newPassword);
        auditLogService.logAction(
            userUtils.getCurrentUserId(),
            userUtils.getCurrentUserEmail(),
            "reset_password",
            "",
            "Reset password for user " + userId,
            "success"
        );
        Map<String, String> result = new HashMap<>();
        result.put("message", "Password reset successfully");
        return ResponseEntity.ok(ApiResponse.success("Password reset successfully", result));
    }

    /**
     * Delete user
     */
    @DeleteMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteUser(@PathVariable Long userId) {
        log.info("Deleting user {}", userId);
        userService.deleteUser(userId);
        auditLogService.logAction(
            userUtils.getCurrentUserId(),
            userUtils.getCurrentUserEmail(),
            "delete_user",
            "",
            "Deleted user " + userId,
            "success"
        );
        Map<String, Boolean> result = new HashMap<>();
        result.put("success", true);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully", result));
    }

    /**
     * Get audit logs
     */
    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<Page<AuditLogDTO>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<AuditLogDTO> logs = auditLogService.getAllAuditLogs(page, size);
        String message = localizationUtils.getLocalizedMessage(MessageKeys.SUCCESS);
        return ResponseEntity.ok(ApiResponse.success(message, logs));
    }

    /**
     * Get user audit logs
     */
    @GetMapping("/audit-logs/user/{userId}")
    public ResponseEntity<ApiResponse<List<AuditLogDTO>>> getUserAuditLogs(@PathVariable Long userId) {
        List<AuditLogDTO> logs = auditLogService.getUserAuditLogs(userId);
        String message = localizationUtils.getLocalizedMessage(MessageKeys.SUCCESS);
        return ResponseEntity.ok(ApiResponse.success(message, logs));
    }

    /**
     * Get admin statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStatistics() {
        Map<String, Object> statistics = new HashMap<>();
        
        List<UserResponse> allUsers = userService.getAllUsers();
        statistics.put("totalUsers", allUsers.size());
        statistics.put("activeUsers", allUsers.stream().filter(u -> u.getIsActive()).count());
        statistics.put("inactiveUsers", allUsers.stream().filter(u -> !u.getIsActive()).count());
        
        Map<String, Long> roleBreakdown = allUsers.stream()
            .collect(Collectors.groupingBy(u -> u.getRole() != null ? u.getRole() : "UNKNOWN", Collectors.counting()));
        statistics.put("roleBreakdown", roleBreakdown);
        
        return ResponseEntity.ok(ApiResponse.success("Statistics retrieved", statistics));
    }
}
