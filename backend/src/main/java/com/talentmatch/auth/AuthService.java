package com.talentmatch.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.auth.dto.AuthResponse;
import com.talentmatch.auth.dto.LoginRequest;
import com.talentmatch.auth.dto.RegisterRequest;
import com.talentmatch.common.exception.UnauthorizedException;
import com.talentmatch.security.JwtService;
import com.talentmatch.user.Role;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;
import com.talentmatch.user.UserService;
import com.talentmatch.user.dto.UserResponse;

@Service
public class AuthService {

    /** BCrypt hash of a random value: keeps the response time similar when the email is unknown. */
    private static final String DUMMY_HASH = "$2a$10$7EqJtq98hPqEX7fNZaFWoO5aW0n2rZ0p3rXKqzQ6pD7cJ6Z2bJ1eW";

    private final UserRepository users;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, UserService userService, PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.users = users;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(request.email().trim()).orElse(null);
        boolean passwordOk = passwordEncoder.matches(request.password(), user == null ? DUMMY_HASH : user.getPasswordHash());
        if (user == null || !passwordOk) {
            throw new UnauthorizedException("Invalid email or password");
        }
        if (!user.isActive()) {
            throw new UnauthorizedException("This account is deactivated. Contact an administrator");
        }
        return toResponse(user);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        User user = userService.createAccount(request.email(), request.password(), request.firstName(),
            request.lastName(), request.phone(), Role.CANDIDATE);
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresAt(), UserResponse.from(user));
    }
}