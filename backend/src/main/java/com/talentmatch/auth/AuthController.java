package com.talentmatch.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.talentmatch.auth.dto.AuthResponse;
import com.talentmatch.auth.dto.LoginRequest;
import com.talentmatch.auth.dto.RegisterRequest;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.UserService;
import com.talentmatch.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Log in with email and password; returns a JWT valid 2 hours")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirements
    @Operation(summary = "Self-register as a candidate")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/me")
    @Operation(summary = "Current authenticated user")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser me) {
        return userService.get(me.id());
    }

    /**
     * Stateless logout: the server keeps no session, so the client must discard its token.
     * The token remains technically valid until it expires (2 h); deactivated accounts are
     * rejected immediately because every request reloads the user.
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Log out (client discards the token; see limitations in ARCHITECTURE §7)")
    public void logout() {
        // Nothing to invalidate server-side with stateless JWT.
    }
}