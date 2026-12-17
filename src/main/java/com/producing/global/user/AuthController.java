package com.producing.global.user;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.producing.global.user.dto.AuthResponse;
import com.producing.global.user.dto.LoginRequest;
import com.producing.global.user.dto.RegisterRequest;


import jakarta.validation.Valid;

import com.producing.global.common.ApiResponse;


import lombok.RequiredArgsConstructor;

@RestController 
@RequestMapping ("/api/v1/auth")
@RequiredArgsConstructor 
public class AuthController {

    private final AuthService authService;

    @PostMapping ("/register")
    public ResponseEntity<ApiResponse<AuthResponse>>register(
        @Valid @RequestBody RegisterRequest request
    ) throws Exception {

        AuthResponse authResponse = authService.register(request);

        return ResponseEntity.ok(
            ApiResponse.ok(
                authResponse
            )
        );
    }

    @PostMapping ("/login")
    public ResponseEntity<ApiResponse<AuthResponse>>login(
        @Valid @RequestBody LoginRequest request
    ) throws Exception {

        AuthResponse authResponse = authService.login(request);

        return ResponseEntity.ok(
            ApiResponse.ok(
                authResponse
            )
        );
    }
    
}
//localhost:5000/api/v1/auth/register