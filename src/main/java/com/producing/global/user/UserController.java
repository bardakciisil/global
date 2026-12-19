package com.producing.global.user;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.producing.global.common.ApiResponse;
import com.producing.global.security.AuthPrincipal;
import com.producing.global.security.CurrentUser;
import com.producing.global.user.dto.UserResponse;

import jakarta.annotation.Generated;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getUserProfile(
        @CurrentUser UUID userId
    ) {

        User user = userService.getById(userId);
        UserResponse userResponse = UserResponse.from(user);

        return ResponseEntity.ok(
            ApiResponse.ok(
                userResponse
            )
        );
    }

}
