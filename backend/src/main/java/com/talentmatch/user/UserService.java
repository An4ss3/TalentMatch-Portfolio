package com.talentmatch.user;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.audit.AuditService;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateProfileRepository;
import com.talentmatch.common.exception.BadRequestException;
import com.talentmatch.common.exception.ConflictException;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.common.web.Specs;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.dto.ChangePasswordRequest;
import com.talentmatch.user.dto.CreateUserRequest;
import com.talentmatch.user.dto.UpdateMeRequest;
import com.talentmatch.user.dto.UpdateUserRequest;
import com.talentmatch.user.dto.UserResponse;

import jakarta.persistence.criteria.Predicate;

@Service
public class UserService {

    private static final Map<String, String> SORTABLE = Map.of(
        "lastName", "lastName", "email", "email", "role", "role", "createdAt", "createdAt", "active", "active");

    private final UserRepository users;
    private final CandidateProfileRepository profiles;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public UserService(UserRepository users, CandidateProfileRepository profiles, PasswordEncoder passwordEncoder,
                       AuditService audit) {
        this.users = users;
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    // ---------------------------------------------------------------- admin

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String q, Role role, Boolean active, int page, int size, String sort) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (Specs.hasText(q)) {
                p.add(Specs.containsAny(cb, q, root.get("firstName"), root.get("lastName"), root.get("email")));
            }
            if (role != null) p.add(cb.equal(root.get("role"), role));
            if (active != null) p.add(cb.equal(root.get("active"), active));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PageResponse.of(users.findAll(spec, Paging.of(page, size, sort, SORTABLE, Sort.by("lastName"))),
            UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request, AuthenticatedUser actor) {
        User user = createAccount(request.email(), request.password(), request.firstName(), request.lastName(),
            request.phone(), request.role());
        audit.record(actor.id(), "USER_CREATED", "User", user.getId(), user.getRole() + " " + user.getEmail());
        return UserResponse.from(user);
    }

    /** Creates an account (and an empty profile for candidates). Used by admin creation and self-registration. */
    @Transactional
    public User createAccount(String email, String password, String firstName, String lastName, String phone, Role role) {
        String normalizedEmail = email.trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = new User(normalizedEmail, passwordEncoder.encode(password), firstName.trim(), lastName.trim(), role);
        user.setPhone(blankToNull(phone));
        users.saveAndFlush(user);
        if (role == Role.CANDIDATE) {
            profiles.save(new CandidateProfile(user));
        }
        return user;
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, AuthenticatedUser actor) {
        User user = find(id);
        String email = request.email().trim().toLowerCase();
        if (!email.equalsIgnoreCase(user.getEmail()) && users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        user.setEmail(email);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(blankToNull(request.phone()));
        audit.record(actor.id(), "USER_UPDATED", "User", user.getId(), user.getEmail());
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse setActive(Long id, boolean active, AuthenticatedUser actor) {
        User user = find(id);
        if (!active && user.getId().equals(actor.id())) {
            throw new ConflictException("You cannot deactivate your own account");
        }
        if (user.isActive() != active) {
            user.setActive(active);
            audit.record(actor.id(), active ? "USER_REACTIVATED" : "USER_DEACTIVATED", "User", user.getId(), user.getEmail());
        }
        return UserResponse.from(user);
    }

    // ---------------------------------------------------------------- self-service

    @Transactional
    public UserResponse updateMe(AuthenticatedUser me, UpdateMeRequest request) {
        User user = find(me.id());
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(blankToNull(request.phone()));
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(AuthenticatedUser me, ChangePasswordRequest request) {
        User user = find(me.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    public User find(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}