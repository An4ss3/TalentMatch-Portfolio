package com.talentmatch.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.talentmatch.ApiTestSupport;

class AuthAndAccountApiTest extends ApiTestSupport {

    @Autowired JwtEncoder encoder;

    private static String login(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    // ---------------------------------------------------------------- authentication

    @Test
    void loginWithValidCredentialsReturnsTokenWithoutPasswordHash() throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(login(SARA, "Demo@2026")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.user.role").value("RECRUITER"))
            .andExpect(jsonPath("$.user", not(hasKey("passwordHash"))))
            .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("$2a$");
        String token = body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(SARA));
    }

    @Test
    void loginWithWrongPasswordOrUnknownEmailReturns401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login(SARA, "wrong-pass1")))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid email or password"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login("nobody@x.local", "Demo@2026")))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void deactivatedAccountCannotLogIn() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login(RANIA, "Demo@2026")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("This account is deactivated. Contact an administrator"));
    }

    @Test
    void invalidLoginPayloadReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"not-an-email\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.email").exists())
            .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void missingMalformedOrForgedTokenReturns401() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.jwt")).andExpect(status().isUnauthorized());
        String valid = token(SARA);
        String tampered = valid.substring(0, valid.length() - 4) + (valid.endsWith("AAAA") ? "BBBB" : "AAAA");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tampered)).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenReturns401() throws Exception {
        Instant past = Instant.now().minusSeconds(3 * 3600);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtService.ISSUER).subject(String.valueOf(userId(SARA)))
            .issuedAt(past).expiresAt(past.plusSeconds(3600)).build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired)).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenIssuedBeforeDeactivationIsRejected() throws Exception {
        String candidateToken = token(YASSINE);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + candidateToken)).andExpect(status().isOk());

        patchAs(ADMIN, "{\"active\":false}", "/api/users/{id}/active", userId(YASSINE))
            .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + candidateToken))
            .andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action = 'USER_DEACTIVATED' AND entity_id = ?",
            Integer.class, userId(YASSINE))).isEqualTo(1);
    }

    @Test
    void logoutIsStatelessAndRequiresAuthentication() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isUnauthorized());
        postAs(SARA, "", "/api/auth/logout").andExpect(status().isNoContent());
    }

    // ---------------------------------------------------------------- registration and self-service

    @Test
    void candidateCanRegisterAndDuplicateEmailIsRejected() throws Exception {
        String body = "{\"email\":\"New.Candidate@mail.local\",\"password\":\"Secret123\",\"firstName\":\"New\",\"lastName\":\"Candidate\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("CANDIDATE"))
            .andExpect(jsonPath("$.user.email").value("new.candidate@mail.local"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM candidate_profiles p JOIN users u ON u.id = p.user_id "
            + "WHERE u.email = 'new.candidate@mail.local'", Integer.class)).isEqualTo(1);
    }

    @Test
    void weakPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"weak@mail.local\",\"password\":\"short\",\"firstName\":\"A\",\"lastName\":\"B\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void userCanUpdateOwnAccountAndChangePassword() throws Exception {
        putAs(OMAR, "{\"firstName\":\"Omar\",\"lastName\":\"Tazi\",\"phone\":\"+212 600 111 222\"}", "/api/me")
            .andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("+212 600 111 222"));
        patchAs(OMAR, "{\"currentPassword\":\"wrong\",\"newPassword\":\"NewPass123\"}", "/api/me/password")
            .andExpect(status().isBadRequest());
        patchAs(OMAR, "{\"currentPassword\":\"Demo@2026\",\"newPassword\":\"NewPass123\"}", "/api/me/password")
            .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(login(OMAR, "NewPass123")))
            .andExpect(status().isOk());
    }

    @Test
    void candidateManagesOwnProfile() throws Exception {
        putAs(ADAM, "{\"headline\":\"Junior Angular developer\",\"yearsExperience\":2,\"educationLevel\":\"BAC_PLUS_3\"}",
                "/api/me/candidate-profile")
            .andExpect(status().isOk()).andExpect(jsonPath("$.yearsExperience").value(2));
        putAs(ADAM, "{\"yearsExperience\":99}", "/api/me/candidate-profile")
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.yearsExperience").exists());
        getAs(SARA, "/api/me/candidate-profile").andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- authorization

    @Test
    void onlyAdminCanManageUsers() throws Exception {
        getAs(YASSINE, "/api/users").andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
        getAs(SARA, "/api/users").andExpect(status().isForbidden());
        getAs(ADMIN, "/api/audit-logs").andExpect(status().isOk());
        getAs(SARA, "/api/audit-logs").andExpect(status().isForbidden());
    }

    @Test
    void adminSearchesUsersWithFiltersSortingAndPagination() throws Exception {
        getAs(ADMIN, "/api/users?role=CANDIDATE&size=3&sort=lastName,asc")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(10))
            .andExpect(jsonPath("$.content.length()").value(3))
            .andExpect(jsonPath("$.content[0].lastName").value("Alaoui"))
            .andExpect(jsonPath("$.content[*]", everyItem(not(hasKey("passwordHash")))));
        getAs(ADMIN, "/api/users?q=benali").andExpect(jsonPath("$.totalElements").value(1));
        getAs(ADMIN, "/api/users?q=zzzz").andExpect(jsonPath("$.totalElements").value(0));
        getAs(ADMIN, "/api/users?sort=passwordHash").andExpect(status().isBadRequest());
        getAs(ADMIN, "/api/users?size=500").andExpect(status().isBadRequest());
    }

    @Test
    void adminCreatesUpdatesAndCannotDeactivateItself() throws Exception {
        postAs(ADMIN, "{\"email\":\"new.recruiter@talentmatch.local\",\"password\":\"Recruit123\",\"firstName\":\"New\","
                + "\"lastName\":\"Recruiter\",\"role\":\"RECRUITER\"}", "/api/users")
            .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("RECRUITER"));
        postAs(ADMIN, "{\"email\":\"" + SARA + "\",\"password\":\"Recruit123\",\"firstName\":\"X\",\"lastName\":\"Y\","
                + "\"role\":\"RECRUITER\"}", "/api/users")
            .andExpect(status().isConflict());
        putAs(ADMIN, "{\"email\":\"" + KARIM + "\",\"firstName\":\"Karim\",\"lastName\":\"Haddad-B\"}", "/api/users/{id}",
                userId(KARIM))
            .andExpect(status().isOk()).andExpect(jsonPath("$.lastName").value("Haddad-B"));
        patchAs(ADMIN, "{\"active\":false}", "/api/users/{id}/active", userId(ADMIN)).andExpect(status().isConflict());
        getAs(ADMIN, "/api/users/{id}", 999999).andExpect(status().isNotFound());
    }

    @Test
    void candidateProfileVisibilityFollowsOwnership() throws Exception {
        Long yassine = userId(YASSINE);   // applied to jobs of Karim (4, 6) and Sara (2, 10) and Lina (9)
        Long adam = userId(ADAM);         // applied to jobs 2, 3 (Sara), 6 (Karim), 10 (Sara)
        getAs(SARA, "/api/candidates/{id}/profile", yassine).andExpect(status().isOk());
        getAs(LINA, "/api/candidates/{id}/profile", adam).andExpect(status().isNotFound());
        getAs(OMAR, "/api/candidates/{id}/profile", yassine).andExpect(status().isNotFound());
        getAs(YASSINE, "/api/candidates/{id}/profile", yassine).andExpect(status().isOk());
        getAs(ADMIN, "/api/candidates/{id}/profile", adam).andExpect(status().isOk());
    }

    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title", is("TalentMatch API")))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme", is("bearer")))
            .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
            .andExpect(jsonPath("$.paths['/api/jobs/{id}'].delete").exists())
            .andExpect(jsonPath("$.paths['/api/applications/{id}/status'].patch").exists())
            .andExpect(jsonPath("$.paths['/api/applications/{applicationId}/interviews'].post").exists())
            .andExpect(jsonPath("$.paths['/api/notifications/read-all'].patch").exists())
            .andExpect(jsonPath("$.paths['/api/dashboard'].get").exists());
    }
}