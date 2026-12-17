package com.fpolizzi.smartlead.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocsTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void documentsAllRestEndpointsAndNoUiPages() throws Exception {
        mockMvc.perform(get("/v3/api-docs").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/ai']").doesNotExist())
                .andExpect(jsonPath("$.paths['/leads'].get").exists())
                .andExpect(jsonPath("$.paths['/leads/{leadId}'].get").exists())
                .andExpect(jsonPath("$.paths['/messages'].get").exists())
                .andExpect(jsonPath("$.paths['/messages'].post").exists())
                .andExpect(jsonPath("$.paths['/messages/{messageId}'].put").exists())
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").exists())
                .andExpect(content().string(not(containsString("/ui"))));
    }
}
