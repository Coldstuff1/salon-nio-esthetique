package ca.nio.backend;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * The homepage's summary over HTTP against a real Postgres. Each test starts from the text the migration seeds
 * and rolls back.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomePageIntegrationTest {

    static final String ADMIN = "/api/admin/home-page";
    static final String PUBLIC = "/api/public/home-page";
    static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mockMvc;

    @Test
    void startsWithTheSummaryTheHomepageAlwaysHad() throws Exception {
        expectSeededSummary();
    }

    @Test
    void editsTheSummary() throws Exception {
        save(" Welcome in ", " Bienvenue ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.en").value("Welcome in"));

        mockMvc.perform(get(PUBLIC))
                .andExpect(jsonPath("$.summary.en").value("Welcome in"))
                .andExpect(jsonPath("$.summary.fr").value("Bienvenue"));
    }

    @Test
    void dropsABlankFrenchSummary() throws Exception {
        save("Welcome in", " ").andExpect(status().isOk());

        mockMvc.perform(get(PUBLIC))
                .andExpect(jsonPath("$.summary.en").value("Welcome in"))
                .andExpect(jsonPath("$.summary.fr").value((Object) null));
    }

    @Test
    void refusesMissingOrOverlongText() throws Exception {
        save(" ", "Bienvenue")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields").value(contains("summary.en")));
        save("x".repeat(501), "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields").value(contains("summary.en")));
        save("Welcome in", "x".repeat(501))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields").value(contains("summary.fr")));

        expectSeededSummary();
    }

    private void expectSeededSummary() throws Exception {
        mockMvc.perform(get(PUBLIC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.en").value(startsWith("A cozy space to care for your skin")))
                .andExpect(jsonPath("$.summary.fr").value(startsWith("Un espace douillet")));
    }

    private ResultActions save(String en, String fr) throws Exception {
        return mockMvc.perform(put(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("summary", Map.of("en", en, "fr", fr))))
                .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

}
