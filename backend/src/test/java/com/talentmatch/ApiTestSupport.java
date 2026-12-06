package com.talentmatch;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.security.JwtService;
import com.talentmatch.user.UserRepository;

/**
 * Base class for API tests against the local TalentMatch database (demo seed).
 * Each test runs in a transaction that is rolled back.
 */
@SpringBootTest(properties = TestProperties.JWT_SECRET)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
public abstract class ApiTestSupport {

    // Demo accounts (V2__seed_demo.sql)
    protected static final String ADMIN = "admin@talentmatch.local";
    protected static final String SARA = "sara.benali@talentmatch.local";     // recruiter of jobs 1, 2, 3, 10
    protected static final String KARIM = "karim.haddad@talentmatch.local";   // recruiter of jobs 4, 5, 6, 11
    protected static final String LINA = "lina.moreau@talentmatch.local";     // recruiter of jobs 7, 8, 9, 12
    protected static final String YASSINE = "yassine.amrani@mail.local";      // candidate id 5
    protected static final String OMAR = "omar.tazi@mail.local";              // candidate id 7
    protected static final String ADAM = "adam.berrada@mail.local";           // candidate id 13
    protected static final String RANIA = "rania.lahlou@mail.local";          // deactivated candidate

    @Autowired protected MockMvc mvc;
    @Autowired protected JwtService jwtService;
    @Autowired protected UserRepository users;
    @Autowired protected JdbcTemplate jdbc;

    protected String token(String email) {
        return jwtService.issue(users.findByEmailIgnoreCase(email).orElseThrow()).value();
    }

    protected Long userId(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    protected ResultActions getAs(String email, String url, Object... vars) throws Exception {
        return mvc.perform(auth(get(url, vars), email));
    }

    protected ResultActions postAs(String email, String json, String url, Object... vars) throws Exception {
        return mvc.perform(auth(post(url, vars), email).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions putAs(String email, String json, String url, Object... vars) throws Exception {
        return mvc.perform(auth(put(url, vars), email).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions patchAs(String email, String json, String url, Object... vars) throws Exception {
        return mvc.perform(auth(patch(url, vars), email).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions deleteAs(String email, String url, Object... vars) throws Exception {
        return mvc.perform(auth(delete(url, vars), email));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String email) {
        return email == null ? request : request.header("Authorization", "Bearer " + token(email));
    }
}