package com.accounting.services;


import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.accounting.components.LocalizationUtils;
import com.accounting.entities.RoleEntity;
import com.accounting.entities.UserEntity;
import com.accounting.exceptions.DataNotFoundException;
import com.accounting.exceptions.InvalidParamException;
import com.accounting.models.request.CreateUserRequest;
import com.accounting.models.response.AuthResponse;
import com.accounting.models.response.UserResponse;
import com.accounting.repositories.RoleRepository;
import com.accounting.repositories.UserRepository;
import com.accounting.utils.MessageKeys;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor


public class UserService {

    private final UserRepository userRepository;
    private final LocalizationUtils localizationUtils;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final RoleRepository roleRepository;
    private final ModelMapper modelMapper;
    private final AuditLogService auditLogService;

    @Value("${google.oauth2.client-id}")
    private String googleClientId;

    @Value("${google.oauth2.client-secret}")
    private String googleClientSecret;


    /**
     * Lấy profile của chính mình
     */
    public UserResponse getProfie() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserEntity user = (UserEntity) authentication.getPrincipal();
        return mapToUserResponse(user);
    }

    /**
     * Lấy info public của một user khác
     */
    public UserResponse getUserById(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    String message = localizationUtils.getLocalizedMessage(MessageKeys.DATA_NOT_FOUND);
                    return new InvalidParamException(message);
                });
        return mapToUserResponse(user);
    }

    /**
     * Lấy user theo email
     */
    public UserResponse getUserByEmail(String email) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    String message = localizationUtils.getLocalizedMessage(MessageKeys.DATA_NOT_FOUND);
                    return new com.accounting.exceptions.InvalidParamException(message);
                });
        return mapToUserResponse(user);
    }


    @Transactional
    public AuthResponse googleLogin(String credentialToken) {
        try {
            // 1. Khởi tạo "máy quét" Token chính chủ của Google
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                    new NetHttpTransport(), new GsonFactory())
                    .setAudience(Collections.singletonList(googleClientId))
                    .build();

            // 2. Xác minh cái token mà React vừa gửi lên
            GoogleIdToken idToken = verifier.verify(credentialToken);
            if (idToken == null) {
                throw new InvalidParamException("Token Google không hợp lệ hoặc đã hết hạn.");
            }

            // 3. Giải mã lấy thông tin User ngay tại chỗ (Không cần gọi thêm API sang Google)
            GoogleIdToken.Payload payload = idToken.getPayload();
            String email = payload.getEmail();
            String name = (String) payload.get("name");
            String pictureUrl = (String) payload.get("picture");
            String googleId = payload.getSubject();

            // 4. XỬ LÝ LOGIC DATABASE (Tái sử dụng logic xuất sắc của bạn)
            Optional<UserEntity> userByGoogleId = userRepository.findByGoogleId(googleId); // Nhớ tạo hàm này trong Repository nhé
            UserEntity user;

            if (userByGoogleId.isPresent()) {
                // KỊCH BẢN 1: Đã từng đăng nhập Google rồi -> Cứ thế mà vào
                user = userByGoogleId.get();

                // Tính năng xịn: Nếu họ đổi email trên Google, hệ thống mình tự cập nhật theo luôn
                if (!user.getEmail().equals(email)) {
                    user.setEmail(email);
                    userRepository.save(user);
                }

            } else {
                // Tầng 2: Không tìm thấy googleId. Quét xem email này đã đăng ký thường (bằng mật khẩu) bao giờ chưa?
                Optional<UserEntity> userByEmail = userRepository.findByEmail(email);

                if (userByEmail.isPresent()) {
                    // KỊCH BẢN 2: Thấy email cũ -> Gộp tài khoản (Merge Account)
                    user = userByEmail.get();
                    linkGoogleAccount(user, googleId);
                } else {
                    // KỊCH BẢN 3: Không tìm thấy cả GoogleId lẫn Email -> Người dùng hoàn toàn mới
                    user = createGoogleUser(email, name, pictureUrl, googleId);
                }
            }

// Chốt chặn an ninh: Kiểm tra xem tài khoản (dù cũ hay mới) có đang bị Admin khóa không
            if (user.getIsActive() != null && !user.getIsActive()) {
                throw new InvalidParamException("Tài khoản của bạn đã bị khóa.");
            }


            // 5. Cấp 2 cái thẻ quen thuộc của KLTN_Travel
            String token = jwtService.generateAccessToken(user);
            String refreshToken = jwtService.generateRefreshToken(user);

            // Ghi nhật ký truy cập (Audit Log) vào MongoDB
            auditLogService.logAction(
                    user.getId(),
                    user.getEmail(),
                    "login_google",
                    "",
                    "User logged in via Google OAuth",
                    "success"
            );

            return AuthResponse.builder()
                    .accessToken(token)
                    .refreshToken(refreshToken)
                    .user(mapToUserResponse(user))
                    .build();

        } catch (InvalidParamException e) {
            throw e; // Trả đúng lỗi do mình tự định nghĩa ra Controller
        } catch (Exception e) {
            throw new RuntimeException("Xác thực Google OAuth thất bại: " + e.getMessage());
        }
    }

    @Transactional
    public AuthResponse login(com.accounting.models.request.LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);
            UserEntity user = (UserEntity) authentication.getPrincipal();

            if (user.getIsActive() != null && !user.getIsActive()) {
                throw new InvalidParamException("Tài khoản của bạn đã bị khóa");
            }

            String token = jwtService.generateAccessToken(user);
            String refreshToken = jwtService.generateRefreshToken(user);

            // Ghi nhật ký truy cập (Audit Log) vào MongoDB
            auditLogService.logAction(
                    user.getId(),
                    user.getEmail(),
                    "login_local",
                    "",
                    "User logged in via Email/Password",
                    "success"
            );

            return AuthResponse.builder()
                    .accessToken(token)
                    .refreshToken(refreshToken)
                    .user(mapToUserResponse(user))
                    .build();
        } catch (org.springframework.security.core.AuthenticationException e) {
            throw new InvalidParamException("Email hoặc mật khẩu không chính xác");
        }
    }



    @Transactional
    protected UserEntity createGoogleUser(String email, String name, String pictureUrl, String gooogleId) {
        RoleEntity userRole = roleRepository.findByNameIgnoreCase("USER")
                .orElseThrow(() -> new DataNotFoundException("Role USER không tồn tại"));

        UserEntity user = UserEntity.builder()
                .email(email)
                // Sinh bừa một cái mật khẩu mã hóa vì user Google không dùng mật khẩu này
                .password(passwordEncoder.encode(java.util.UUID.randomUUID().toString()))
                .fullName(name != null ? name : email.split("@")[0])
                .avatarUrl(pictureUrl)
                .role(userRole) // Nhớ mở comment trường này ra nhé để phân quyền
//                .isEmailVerified(false) // Google đã xác thực thì mình tin luôn
                .isActive(true)
                .isGoogleLinked(true)
                .googleId(gooogleId)
//                .facebookId("0")
                .build();

        return userRepository.save(user);
    }

    private void linkGoogleAccount(UserEntity user, String googleId) {
        // Nếu tài khoản cũ chưa link với Google, thì bây giờ link lại
        if (user.getIsGoogleLinked() == null || !user.getIsGoogleLinked()) {
            user.setIsGoogleLinked(true);
            user.setGoogleId(googleId);
            userRepository.save(user); // Lưu cập nhật xuống Database
        }
    }

    private UserResponse mapToUserResponse(UserEntity user) {
        UserResponse response = modelMapper.map(user, UserResponse.class);
        // Custom mapping for role (only set the role name)
        response.setRole(user.getRole() != null ? user.getRole().getName() : null);
        // Handle boolean fields
        response.setIsGoogleLinked(user.getIsGoogleLinked() != null ? user.getIsGoogleLinked() : false);
        return response;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    /**
     * Get all users (Admin)
     */
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::mapToUserResponse)
                .collect(Collectors.toList());
    }

    /**
     * Create new user (Admin)
     */
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new InvalidParamException("Email already exists");
        }

        RoleEntity role = request.getRoleId() != null
                ? roleRepository.findById(request.getRoleId())
                        .orElseThrow(() -> new DataNotFoundException("Role not found"))
                : roleRepository.findByNameIgnoreCase("USER")
                        .orElseThrow(() -> new DataNotFoundException("Role USER not found"));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserEntity currentUser = (UserEntity) authentication.getPrincipal();

        if (role != null && "SUPER_ADMIN".equalsIgnoreCase(role.getName()) && 
            (currentUser.getRole() == null || !"SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().getName()))) {
            throw new InvalidParamException("Chỉ Super Admin mới có quyền tạo tài khoản Super Admin.");
        }

        UserEntity user = UserEntity.builder()
                .email(request.getEmail())
                .fullName(request.getFullName())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(role)
                .isActive(true)
                .isGoogleLinked(false)
                .build();

        UserEntity savedUser = userRepository.save(user);
        return mapToUserResponse(savedUser);
    }

    /**
     * Update user role (Admin)
     */
    @Transactional
    public UserResponse updateUserRole(Long userId, Long roleId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        checkAdminPermission(user);

        RoleEntity role = roleRepository.findById(roleId)
                .orElseThrow(() -> new DataNotFoundException("Role not found"));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserEntity currentUser = (UserEntity) authentication.getPrincipal();

        if (role != null && "SUPER_ADMIN".equalsIgnoreCase(role.getName()) && 
            (currentUser.getRole() == null || !"SUPER_ADMIN".equalsIgnoreCase(currentUser.getRole().getName()))) {
            throw new InvalidParamException("Chỉ Super Admin mới có quyền cấp phát chức vụ Super Admin.");
        }

        user.setRole(role);
        UserEntity updated = userRepository.save(user);
        return mapToUserResponse(updated);
    }

    /**
     * Update user status (Admin)
     */
    @Transactional
    public UserResponse updateUserStatus(Long userId, Boolean isActive) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        checkAdminPermission(user);

        user.setIsActive(isActive);
        UserEntity updated = userRepository.save(user);
        return mapToUserResponse(updated);
    }

    /**
     * Reset user password (Admin)
     */
    @Transactional
    public void resetUserPassword(Long userId, String newPassword) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        checkAdminPermission(user);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /**
     * Delete user (Admin - soft delete)
     */
    @Transactional
    public void deleteUser(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFoundException("User not found"));

        checkAdminPermission(user);

        user.setIsActive(false);
        userRepository.save(user);
    }

    private void checkAdminPermission(UserEntity targetUser) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserEntity currentUser = (UserEntity) authentication.getPrincipal();

        // 1. Không ai được phép chạm vào Super Admin
        if (targetUser.getRole() != null && "SUPER_ADMIN".equalsIgnoreCase(targetUser.getRole().getName())) {
            throw new InvalidParamException("Không thể thao tác trên tài khoản Super Admin.");
        }

        // 2. Admin không được thao tác trên Admin khác
        if (currentUser.getRole() != null && "ADMIN".equalsIgnoreCase(currentUser.getRole().getName()) && 
            targetUser.getRole() != null && "ADMIN".equalsIgnoreCase(targetUser.getRole().getName())) {
            throw new InvalidParamException("Admin ngang hàng không thể thao tác trên tài khoản của nhau.");
        }
    }
}
