package com.accounting.models.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {

    @NotNull(message = "ID không được để trống")
    private Long id;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    private String email;

    @NotBlank(message = "Tên không được để trống")
    @Size(min = 2, max = 100, message = "Tên phải từ 2 đến 100 ký tự")
    private String fullName;

    @Size(max = 500, message = "URL ảnh không được vượt quá 500 ký tự")
    private String avatarUrl;

    @Size(max = 50, message = "Vai trò không được vượt quá 50 ký tự")
    private String role;

    private Boolean isActive;
//
//    @Size(max = 200, message = "Địa chỉ không được vượt quá 200 ký tự")
//    private String address;
//
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
//
//    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
//    private String phone;
//
//    @Size(max = 500, message = "Bio không được vượt quá 500 ký tự")
//    private String bio;

    @Size(max = 500, message = "Google ID không được vượt quá 500 ký tự")
    private String googleId;

//    @Size(max = 500, message = "Facebook ID không được vượt quá 500 ký tự")
//    private String facebookId;
//
    private Boolean isGoogleLinked;
//
//    private Boolean isFacebookLinked;
//
//    private Boolean isEmailVerified;
}


