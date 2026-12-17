package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.service.UserAccountService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Changing the own password, the audit log and the Content-Security-Policy. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:account-test;DB_CLOSE_DELAY=-1",
        "app.demo-datasource.url=jdbc:h2:mem:account-demo;DB_CLOSE_DELAY=-1",
        "app.bootstrap.admin.username=admin",
        "app.bootstrap.admin.password=admin-dev-password"
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AccountSecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserAccountService accounts;

    private String newAccount() {
        String name = "own-" + UUID.randomUUID().toString().substring(0, 8);
        accounts.create(name, "first-password", Role.USER);
        return name;
    }

    private MockHttpSession logIn(String name, String password) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(name).password(password))
                .andExpect(authenticated())
                .andReturn().getRequest().getSession(false);
    }

    private ResultActions change(MockHttpSession session, String current, String next, String confirmation)
            throws Exception {
        return mvc.perform(post("/ui/account/password").session(session).with(csrf())
                .param("currentPassword", current).param("newPassword", next).param("confirmation", confirmation));
    }

    @Test
    void changingTheOwnPasswordEndsTheOtherSessionsOnly() throws Exception {
        String name = newAccount();
        MockHttpSession here = logIn(name, "first-password");
        MockHttpSession elsewhere = logIn(name, "first-password");

        change(here, "first-password", "second-password", "second-password")
                .andExpect(redirectedUrl("/ui/account/password"));

        mvc.perform(get("/ui/messages").session(here)).andExpect(status().isOk());
        mvc.perform(get("/ui/messages").session(elsewhere)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(formLogin().user(name).password("first-password")).andExpect(unauthenticated());
        mvc.perform(formLogin().user(name).password("second-password")).andExpect(authenticated());
    }

    @Test
    void aWrongCurrentPasswordOrAMistypedNewOneChangesNothing() throws Exception {
        String name = newAccount();
        MockHttpSession session = logIn(name, "first-password");

        change(session, "not-my-password", "second-password", "second-password")
                .andExpect(content().string(containsString("is not your current password")));
        change(session, "first-password", "second-password", "other-password")
                .andExpect(content().string(containsString("the two new passwords differ")));
        change(session, "first-password", "short", "short").andExpect(status().isOk());

        mvc.perform(formLogin().user(name).password("first-password")).andExpect(authenticated());
    }

    @Test
    void theSharedDemoAccountCannotChangeItsPassword() throws Exception {
        mvc.perform(get("/ui/account/password").with(user("demo").roles("DEMO"))).andExpect(status().isForbidden());
    }

    @Test
    void failedLoginsAreLoggedWithoutUnknownNames(CapturedOutput output) throws Exception {
        String name = newAccount();

        mvc.perform(formLogin().user(name).password("wrong-password")).andExpect(unauthenticated());
        mvc.perform(formLogin().user("typed-a-password-here").password("x")).andExpect(unauthenticated());

        assertThat(output).contains("Failed login: account=" + name)
                .contains("Failed login: account=<unknown>")
                .doesNotContain("account=typed-a-password-here");
    }

    @Test
    void pagesSendAContentSecurityPolicyAndServeTheirScripts() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self';")))
                .andExpect(content().string(containsString("integrity=\"sha384-")));
        mvc.perform(get("/js/app.js")).andExpect(status().isOk());
        mvc.perform(get("/js/leads-list.js")).andExpect(status().isOk());
        mvc.perform(get("/css/app.css")).andExpect(status().isOk());
        mvc.perform(get("/swagger-ui.html").with(user("admin").roles("ADMIN")))
                .andExpect(header().doesNotExist("Content-Security-Policy"));
    }
}
