package ca.nio.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import ca.nio.backend.model.HomeCard;
import ca.nio.backend.repositories.HomeCardRepository;
import tools.jackson.databind.json.JsonMapper;

/**
 * The homepage's treatment cards over HTTP against a real Postgres. Each test starts from the three cards the
 * migration seeds and rolls back.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomeCardIntegrationTest {

    static final String ADMIN = "/api/admin/home-cards";
    static final String PUBLIC = "/api/public/home-cards";
    static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mockMvc;
    @Autowired
    HomeCardRepository homeCards;

    @Test
    void startsWithTheCardsTheHomepageAlwaysHad() throws Exception {
        mockMvc.perform(get(PUBLIC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title.en").value(contains("Facials", "Waxing", "Brows")))
                .andExpect(jsonPath("$[*].title.fr")
                        .value(contains("Soins du visage", "Épilation à la cire", "Sourcils")));
    }

    @Test
    void addsACardAtTheEndWithFrenchOptional() throws Exception {
        send(post(ADMIN), card(" Massage ", " ", "Relaxing"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title.en").value("Massage"))
                .andExpect(jsonPath("$.title.fr").value((Object) null))
                .andExpect(jsonPath("$.visible").value(true));

        mockMvc.perform(get(PUBLIC))
                .andExpect(jsonPath("$[*].title.en").value(contains("Facials", "Waxing", "Brows", "Massage")));
    }

    @Test
    void addsTheFirstCardWhenThereAreNone() throws Exception {
        homeCards.deleteAll();

        send(post(ADMIN), card("Massage", "Massage", "Relaxing")).andExpect(status().isCreated());

        mockMvc.perform(get(PUBLIC)).andExpect(jsonPath("$[*].title.en").value(contains("Massage")));
    }

    @Test
    void editsAndHidesACard() throws Exception {
        UUID id = ids().get(1);
        send(put(ADMIN + "/" + id), card("Sugaring", "Épilation au sucre", "Gentle"))
                .andExpect(status().isOk());
        mockMvc.perform(get(PUBLIC))
                .andExpect(jsonPath("$[1].title.en").value("Sugaring"))
                .andExpect(jsonPath("$[1].title.fr").value("Épilation au sucre"))
                .andExpect(jsonPath("$[1].text.en").value("Gentle"));

        send(put(ADMIN + "/" + id), Map.of("title", Map.of("en", "Sugaring"), "text", Map.of("en", "Gentle"),
                "visible", false)).andExpect(status().isOk());

        mockMvc.perform(get(PUBLIC)).andExpect(jsonPath("$[*].title.en").value(contains("Facials", "Brows")));
        mockMvc.perform(get(ADMIN).with(admin()))
                .andExpect(jsonPath("$[*].visible").value(contains(true, false, true)));
    }

    @Test
    void deletesACard() throws Exception {
        UUID id = ids().getFirst();
        mockMvc.perform(delete(ADMIN + "/" + id).with(admin())).andExpect(status().isNoContent());

        assertThat(homeCards.existsById(id)).isFalse();
        mockMvc.perform(delete(ADMIN + "/" + id).with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("home-card-not-found"));
        send(put(ADMIN + "/" + id), card("Gone", "", "Gone")).andExpect(status().isNotFound());
    }

    @Test
    void reordersTheCards() throws Exception {
        List<UUID> reversed = ids().reversed();

        send(put(ADMIN + "/order"), Map.of("ids", reversed))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title.en").value(contains("Brows", "Waxing", "Facials")));

        mockMvc.perform(get(PUBLIC))
                .andExpect(jsonPath("$[*].title.en").value(contains("Brows", "Waxing", "Facials")));
    }

    @Test
    void refusesAnOrderThatDoesNotMatchTheCurrentCards() throws Exception {
        List<UUID> ids = ids();
        List<UUID> unknown = new ArrayList<>(ids);
        unknown.set(0, UUID.randomUUID());

        for (List<UUID> stale : List.of(ids.subList(0, 2), unknown, List.of(ids.get(0), ids.get(0), ids.get(1)))) {
            send(put(ADMIN + "/order"), Map.of("ids", stale))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("concurrent-update"));
        }
        assertThat(ids()).isEqualTo(ids);
    }

    @Test
    void refusesMissingOrOverlongText() throws Exception {
        send(post(ADMIN), card(" ", "Massage", "Relaxing"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields").value(contains("title.en")));
        send(post(ADMIN), card("x".repeat(121), "", "Relaxing"))
                .andExpect(jsonPath("$.fields").value(contains("title.en")));
        send(post(ADMIN), card("Massage", "", "x".repeat(501)))
                .andExpect(jsonPath("$.fields").value(contains("text.en")));
    }

    private List<UUID> ids() {
        return homeCards.findAllByOrderByDisplayOrderAscIdAsc().stream().map(HomeCard::getId).toList();
    }

    private static Map<String, Object> card(String titleEn, String titleFr, String textEn) {
        return Map.of("title", Map.of("en", titleEn, "fr", titleFr), "text", Map.of("en", textEn));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)).with(admin()));
    }

    private static RequestPostProcessor admin() {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

}
