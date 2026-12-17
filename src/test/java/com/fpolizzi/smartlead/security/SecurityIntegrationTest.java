package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.dto.LeadAnalysisResponse;
import com.fpolizzi.smartlead.entity.AppUser;
import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import com.fpolizzi.smartlead.service.LeadQualificationService;
import com.fpolizzi.smartlead.service.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logs in with the dev accounts against both H2 databases. Only the AI is mocked. */
// Own databases and a fixed admin login, so a developer's .env cannot change what these tests log in with.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:security-test;DB_CLOSE_DELAY=-1",
        "app.demo-datasource.url=jdbc:h2:mem:security-demo-sandbox;DB_CLOSE_DELAY=-1",
        "app.bootstrap.admin.username=admin",
        "app.bootstrap.admin.password=admin-dev-password"
})
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static final RequestPostProcessor ADMIN = httpBasic("admin", "admin-dev-password");
    private static final RequestPostProcessor USER = httpBasic("user", "user-dev-password");
    private static final RequestPostProcessor DEMO = httpBasic("demo", "demo-dev-password");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private UserAccountService accounts;

    @Autowired
    @Qualifier("primaryDataSource")
    private DataSource primaryDataSource;

    @Autowired
    @Qualifier("demoDataSource")
    private DataSource demoDataSource;

    @MockitoBean
    private LeadQualificationService qualification;

    @BeforeEach
    void everyMessageIsALead() {
        when(qualification.qualifyMessage(anyString())).thenReturn(new LeadAnalysisResponse(
                true, "Security check lead", "partnership", "low", "Summary", null));
    }

    @ParameterizedTest
    @CsvSource({
            "/messages", "/leads"
    })
    void apiRejectsAnonymousRequests(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @ParameterizedTest
    @CsvSource({
            "/ui, ", "/ui/messages", "/ui/leads", "/ui/admin/users", "/swagger-ui.html", "/h2-console/"
    })
    void webPagesSendAnonymousVisitorsToTheLoginForm(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @CsvSource({
            "USER, /ui/messages, 200",
            "USER, /ui/messages/new, 200",
            "USER, /ui/leads, 403",
            "USER, /ui/admin/users, 403",
            "USER, /v3/api-docs, 403",
            "USER, /leads, 403",
            "ADMIN, /ui/leads, 200",
            "ADMIN, /ui/admin/users, 200",
            "ADMIN, /leads, 200",
            "DEMO, /ui/leads, 200",
            "DEMO, /ui/admin/users, 200",
            "DEMO, /leads, 200",
            "DEMO, /h2-console/, 403",
    })
    void rolesLimitWhatCanBeOpened(String role, String path, int expected) throws Exception {
        mvc.perform(get(path).with(user(role.toLowerCase()).roles(role)))
                .andExpect(status().is(expected));
    }

    @Test
    void userCannotDeleteLeads() throws Exception {
        mvc.perform(post("/ui/leads/delete").param("ids", "1").with(csrf()).with(user("user").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void webFormsNeedACsrfToken() throws Exception {
        mvc.perform(post("/ui/messages").param("message", "no token").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void navigationFollowsTheRole() throws Exception {
        mvc.perform(get("/ui/messages/new").with(user("user").roles("USER")))
                .andExpect(content().string(not(containsString("/ui/leads"))))
                .andExpect(content().string(not(containsString("DEMO DATA"))))
                .andExpect(content().string(containsString("Log out")));
        mvc.perform(get("/ui/messages/new").with(user("demo").roles("DEMO")))
                .andExpect(content().string(containsString("/ui/leads")))
                .andExpect(content().string(containsString("DEMO DATA")));
    }

    @Test
    void usersSeeAndEditOnlyTheirOwnMessages() throws Exception {
        String otherName = "other-" + UUID.randomUUID().toString().substring(0, 8);
        accounts.create(otherName, "other-password", Role.USER);
        RequestPostProcessor other = httpBasic(otherName, "other-password");
        String text = "owned " + UUID.randomUUID();
        send(USER, text);
        long id = idOf(primaryDataSource, text);

        mvc.perform(get("/messages").with(USER)).andExpect(content().string(containsString(text)));
        mvc.perform(get("/messages").with(other)).andExpect(content().string(not(containsString(text))));
        edit(other, id, "hijacked").andExpect(status().isNotFound());
        mvc.perform(get("/ui/messages/{id}/edit", id).with(user(otherName).roles("USER")))
                .andExpect(status().isNotFound());

        String changed = text + " changed";
        edit(USER, id, changed).andExpect(status().isOk());
        mvc.perform(get("/ui/messages/{id}/edit", id).with(user("user").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(changed)));
        mvc.perform(post("/ui/messages/{id}/edit", id).param("message", changed + " again")
                        .with(csrf()).with(user("user").roles("USER")))
                .andExpect(redirectedUrl("/ui/messages"));
        edit(ADMIN, id, changed).andExpect(status().isOk());
    }

    @Test
    void usersCanOpenButNotChangeTheLeadFromTheirOwnMessage() throws Exception {
        String location = mvc.perform(post("/messages").with(USER).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"lead owner check\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        String id = location.substring(location.lastIndexOf('/') + 1);
        String otherName = "peer-" + UUID.randomUUID().toString().substring(0, 8);
        accounts.create(otherName, "peer-password", Role.USER);
        RequestPostProcessor owner = user("user").roles("USER");

        mvc.perform(get("/leads/{id}", id).with(USER)).andExpect(status().isOk());
        mvc.perform(get("/leads/{id}", id).with(httpBasic(otherName, "peer-password")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/ui/leads/{id}", id).with(owner))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Security check lead")))
                .andExpect(content().string(not(containsString("/ui/leads/delete"))))
                .andExpect(content().string(not(containsString("/edit"))));
        mvc.perform(get("/ui/leads/{id}", id).with(user(otherName).roles("USER")))
                .andExpect(status().isNotFound());

        mvc.perform(get("/ui/leads/{id}/edit", id).with(owner)).andExpect(status().isForbidden());
        mvc.perform(post("/ui/leads/{id}/edit", id).with(csrf()).with(owner)).andExpect(status().isForbidden());
        mvc.perform(post("/ui/leads/delete").param("ids", id).with(csrf()).with(owner))
                .andExpect(status().isForbidden());
    }

    @Test
    void nothingADemoDoesReachesThePrimaryDatabase() throws Exception {
        send(ADMIN, "production message " + UUID.randomUUID());
        Map<String, List<Map<String, Object>>> before = snapshot(primaryDataSource);

        String text = "sandbox " + UUID.randomUUID();
        send(DEMO, text);
        long messageId = idOf(demoDataSource, text);
        edit(DEMO, messageId, text + " edited").andExpect(status().isOk());

        RequestPostProcessor demoSession = user("demo").roles("DEMO");
        Long leadId = new JdbcTemplate(demoDataSource)
                .queryForObject("SELECT id FROM ticket WHERE comment_id = ?", Long.class, messageId);
        mvc.perform(post("/ui/leads/{id}/edit", leadId).with(csrf()).with(demoSession)
                        .param("title", "Sandbox title").param("leadType", "OTHER")
                        .param("priority", "HIGH").param("summary", "Sandbox summary"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/ui/leads/delete").param("ids", leadId.toString()).with(csrf()).with(demoSession))
                .andExpect(status().is3xxRedirection());
        String sandboxName = "sandbox-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/ui/admin/users").with(csrf()).with(demoSession)
                        .param("username", sandboxName).param("password", "sandbox-password").param("role", "ADMIN"))
                .andExpect(redirectedUrl("/ui/admin/users"));

        assertThat(snapshot(primaryDataSource)).isEqualTo(before);
        assertThat(users.findByUsername(sandboxName)).isEmpty();
        mvc.perform(formLogin().user(sandboxName).password("sandbox-password")).andExpect(unauthenticated());
        mvc.perform(get("/messages").with(DEMO)).andExpect(content().string(not(containsString("production message"))));
    }

    @Test
    void aDemoCannotLogInWithAnAccountPlantedInTheDemoDatabase() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user("demo").password("demo-dev-password"))
                .andExpect(authenticated().withRoles("DEMO"))
                .andReturn().getRequest().getSession(false);
        String name = "planted-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/ui/admin/users").session(session).with(csrf())
                        .param("username", name).param("password", "planted-password").param("role", "ADMIN"))
                .andExpect(redirectedUrl("/ui/admin/users"));

        // The login is submitted from the demo's own session, so the lookup runs with a demo logged in.
        mvc.perform(post("/login").session(session).with(csrf())
                        .param("username", name).param("password", "planted-password"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void disablingAnAccountEndsItsSessionAndBlocksLogin() throws Exception {
        String name = "leaver-" + UUID.randomUUID().toString().substring(0, 8);
        AppUser leaver = accounts.create(name, "leaver-password", Role.USER);
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user(name).password("leaver-password"))
                .andExpect(authenticated())
                .andReturn().getRequest().getSession(false);
        mvc.perform(get("/ui/messages").session(session)).andExpect(status().isOk());

        mvc.perform(post("/ui/admin/users/{id}/enabled", leaver.getId()).param("enabled", "false")
                        .with(csrf()).with(user("admin").roles("ADMIN")))
                .andExpect(redirectedUrl("/ui/admin/users"));

        mvc.perform(get("/ui/messages").session(session)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().user(name).password("leaver-password")).andExpect(unauthenticated());
    }

    @Test
    void administratorsCannotDisableThemselves() throws Exception {
        Long adminId = users.findByUsername("admin").orElseThrow().getId();

        mvc.perform(post("/ui/admin/users/{id}/enabled", adminId).param("enabled", "false")
                        .with(csrf()).with(user("admin").roles("ADMIN")))
                .andExpect(redirectedUrl("/ui/admin/users"))
                .andExpect(flash().attributeExists("warning"));

        assertThat(users.findByUsername("admin").orElseThrow().isEnabled()).isTrue();
    }

    private void send(RequestPostProcessor who, String text) throws Exception {
        mvc.perform(post("/messages").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + text + "\"}"))
                .andExpect(status().isCreated());
    }

    private ResultActions edit(RequestPostProcessor who, long id, String text)
            throws Exception {
        return mvc.perform(put("/messages/{id}", id).with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"" + text + "\"}"));
    }

    private static long idOf(DataSource database, String text) {
        return new JdbcTemplate(database).queryForObject("SELECT id FROM comment WHERE content = ?", Long.class, text);
    }

    private static Map<String, List<Map<String, Object>>> snapshot(DataSource database) {
        JdbcTemplate jdbc = new JdbcTemplate(database);
        return Map.of(
                "comment", jdbc.queryForList("SELECT * FROM comment ORDER BY id"),
                "ticket", jdbc.queryForList("SELECT * FROM ticket ORDER BY id"),
                "app_user", jdbc.queryForList("SELECT * FROM app_user ORDER BY id"));
    }
}
