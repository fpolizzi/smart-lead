package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.service.provider.GroqProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The login limit and the demo AI limit, with low values. Each test uses its own client address or role. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:limits-test;DB_CLOSE_DELAY=-1",
        "app.demo-datasource.url=jdbc:h2:mem:limits-demo;DB_CLOSE_DELAY=-1",
        "app.bootstrap.admin.username=admin",
        "app.bootstrap.admin.password=admin-dev-password",
        "app.login-limit.max-failures=3",
        "app.demo-ai.daily-limit=1"
})
@AutoConfigureMockMvc
class LimitsIntegrationTest {

    @Autowired
    private MockMvc mvc;

    /** First in provider order, so no real AI service is ever called. */
    @MockitoBean
    private GroqProvider ai;

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    @Test
    void wrongApiPasswordsBlockTheAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/messages").with(from("203.0.113.10")).with(httpBasic("admin", "wrong-password")))
                    .andExpect(status().isUnauthorized());
        }

        // Even the right password is refused now, on the API and on the login form.
        mvc.perform(get("/messages").with(from("203.0.113.10")).with(httpBasic("admin", "admin-dev-password")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
        mvc.perform(post("/login").with(from("203.0.113.10")).with(csrf())
                        .param("username", "admin").param("password", "admin-dev-password"))
                .andExpect(redirectedUrl("/login?blocked"));
        mvc.perform(get("/messages").with(from("203.0.113.11")).with(httpBasic("admin", "admin-dev-password")))
                .andExpect(status().isOk());
    }

    @Test
    void wrongFormPasswordsBlockTheAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/login").with(from("203.0.113.20")).with(csrf())
                            .param("username", "nobody").param("password", "wrong-password"))
                    .andExpect(redirectedUrl("/login?error"));
        }

        mvc.perform(post("/login").with(from("203.0.113.20")).with(csrf())
                        .param("username", "admin").param("password", "admin-dev-password"))
                .andExpect(redirectedUrl("/login?blocked"));
    }

    @Test
    void theDemoHasADailyAiLimitAndOtherRolesDoNot() throws Exception {
        when(ai.generateText(anyString())).thenReturn("{\"isLead\": false}");
        RequestPostProcessor demo = user("demo").roles("DEMO");

        send(demo).andExpect(status().isCreated());
        send(demo).andExpect(status().isTooManyRequests());
        mvc.perform(post("/ui/messages").with(demo).with(csrf()).param("message", "We need a quote"))
                .andExpect(redirectedUrl("/ui/messages"))
                .andExpect(flash().attribute("warning", containsString("saved, but not analysed")));
        send(user("admin").roles("ADMIN")).andExpect(status().isCreated());
    }

    private ResultActions send(RequestPostProcessor who) throws Exception {
        return mvc.perform(post("/messages").with(who).contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"We need a quote\"}"));
    }
}
