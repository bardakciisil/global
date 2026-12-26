package com.producing.global.user;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.security.JwtService;
import com.producing.global.user.dto.AuthResponse;
import com.producing.global.user.dto.LoginRequest;
import com.producing.global.user.dto.RegisterRequest;
import com.producing.global.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An account with this email already exists");
        }

        if (CommonPasswords.LIST.contains(request.password().toLowerCase())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "This password is too common, please choose another one");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = User.register(email,
             passwordHash, 
             request.fullName());
        user = userRepository.save(user);

        return toAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (user.getStatus() == UserStatus.SUSPEND) {
            throw new DisabledException("This account has been suspended");
        }

        return toAuthResponse(user);
    }

    private AuthResponse toAuthResponse(User user) {
        String jwt = jwtService.generateAccessToken(
                user.getId(), user.getEmail(), user.getRole().name());
        return new AuthResponse(
                jwt,
                UserResponse.from(user));
    }

}
