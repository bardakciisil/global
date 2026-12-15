package com.producing.global.user;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.producing.global.user.dto.AuthResponse;
import com.producing.global.user.dto.RegisterRequest;
import com.producing.global.user.dto.UserResponse;
import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional 
    public AuthResponse register(RegisterRequest request) throws Exception {


        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
           throw new Exception("An account with this email already exists");
        }

        if (CommonPasswords.LIST.contains(request.password().toLowerCase())) {
            throw new Exception("Password is too common choose another one");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = User.register(email, passwordHash, request.fullName());
        user = userRepository.save(user);

       
        return toAuthResponse(user);
    }

    private AuthResponse toAuthResponse(User user) {
        return new AuthResponse("dummy access token",UserResponse.from(user)); 
    }

    }

