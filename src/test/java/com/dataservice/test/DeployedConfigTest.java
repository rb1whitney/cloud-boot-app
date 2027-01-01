package com.dataservice.test;

import com.dataservice.DataServiceSpringController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Loads the packaged application.yml: src/test/resources otherwise replaces it entirely
@SpringBootTest(classes = DataServiceSpringController.class, properties = {
        "spring.config.location=file:target/classes/application.yml",
        "spring.profiles.active=h2",
        "spring.datasource.url=jdbc:h2:mem:deployed;MODE=MySQL"
})
public class DeployedConfigTest {

    @Autowired
    WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    public void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    public void createDoesNotRequireAnId() throws Exception {
        mvc.perform(post("/api/v1/data").with(user("t"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"no id\",\"description\":\"client omits it\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    public void probeGroupsAreOpenAndReadinessCoversTheDatabase() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness").with(user("t").roles("ACTUATOR")))
                .andExpect(status().isOk());
    }

    @Test
    public void metricsArePublishedOnlyToAuthenticatedCallers() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").with(user("scraper"))).andExpect(status().isOk());
    }
}
