package com.talentmatch.security;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;

/**
 * Turns a valid JWT into an authentication. The user is reloaded on every request, so a
 * deactivated or deleted account is rejected (401) even with a token issued before deactivation,
 * and the role always comes from the database rather than from the token.
 */
@Component
public class ActiveUserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository users;

    public ActiveUserJwtConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId;
        try {
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new DisabledException("Invalid token subject");
        }
        User user = users.findById(userId)
            .filter(User::isActive)
            .orElseThrow(() -> new DisabledException("Account not found or deactivated"));
        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
        return UsernamePasswordAuthenticationToken.authenticated(principal, null,
            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
    }
}