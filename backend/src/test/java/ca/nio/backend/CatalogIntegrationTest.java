package ca.nio.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import ca.nio.backend.model.LocalizedText;
import ca.nio.backend.model.Product;
import ca.nio.backend.model.ServiceType;
import ca.nio.backend.repositories.ProductRepository;
import ca.nio.backend.repositories.ServiceTypeRepository;
import ca.nio.backend.security.KeycloakJwtAuthenticationConverter;

/**
 * Over HTTP against a real Postgres: the public service and product summaries, admin employee management, client profiles.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CatalogIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ServiceTypeRepository serviceTypes;
    @Autowired
    ProductRepository products;

    JwtRequestPostProcessor admin = keycloakJwt(UUID.randomUUID(), "admin");

    @Test
    void summarisesPricesAcrossEmployeesWhoOfferTheService() throws Exception {
        ServiceType waxing = serviceTypes.save(new ServiceType(text("Waxing " + UUID.randomUUID()), null, text("wax")));
        ServiceType unoffered = serviceTypes.save(new ServiceType(text("Lashes " + UUID.randomUUID()), null, text("eyes")));
        UUID cheap = UUID.randomUUID();
        UUID pricey = UUID.randomUUID();
        UUID inactive = UUID.randomUUID();
        offer(cheap, waxing, 1500, 20);
        offer(pricey, waxing, 4000, 45);
        offer(inactive, waxing, 9900, 90);
        mockMvc.perform(delete("/api/admin/employees/" + inactive).with(admin)).andExpect(status().isNoContent());

        String path = "$[?(@.serviceTypeId == '" + waxing.getId() + "')]";
        mockMvc.perform(get("/api/public/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".minPriceCents").value(1500))
                .andExpect(jsonPath(path + ".maxPriceCents").value(4000))
                .andExpect(jsonPath(path + ".minDurationMinutes").value(20))
                .andExpect(jsonPath(path + ".maxDurationMinutes").value(45))
                .andExpect(jsonPath(path + ".employeeIds.length()").value(2))
                .andExpect(jsonPath("$[?(@.serviceTypeId == '" + unoffered.getId() + "')].minPriceCents")
                        .value((Object) null))
                .andExpect(jsonPath("$[?(@.serviceTypeId == '" + unoffered.getId() + "')].employeeIds.length()")
                        .value(0));
    }

    @Test
    void keepsAServiceListedWhenAnEmployeeIsOutOfStock() throws Exception {
        ServiceType waxing = serviceTypes.save(new ServiceType(text("Waxing " + UUID.randomUUID()), null, text("wax")));
        UUID soldOut = UUID.randomUUID();
        UUID stocked = UUID.randomUUID();
        offer(stocked, waxing, 4000, 45);
        offer(soldOut, waxing, 1500, 20);
        send(put("/api/staff/me/service-offerings/" + waxing.getId()), keycloakJwt(soldOut, "employee"),
                Map.of("priceCents", 1500, "durationMinutes", 20, "outOfStock", true))
                .andExpect(status().isOk());

        String path = "$[?(@.serviceTypeId == '" + waxing.getId() + "')]";
        mockMvc.perform(get("/api/public/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".minPriceCents").value(1500))
                .andExpect(jsonPath(path + ".employeeIds.length()").value(2))
                .andExpect(jsonPath(path + ".availableEmployeeIds.length()").value(1))
                .andExpect(jsonPath(path + ".availableEmployeeIds[0]").value(stocked.toString()));
        mockMvc.perform(get("/api/public/employees/" + stocked + "/offerings"))
                .andExpect(jsonPath("$.services[0].outOfStock").value(false));
    }

    @Test
    void summarisesProductPricesAndKeepsEachEmployeesCostForAdmins() throws Exception {
        Product serum = products.save(new Product(text("Serum " + UUID.randomUUID()), null, "SE-" + UUID.randomUUID()));
        UUID soldOut = UUID.randomUUID();
        UUID stocked = UUID.randomUUID();
        sell(soldOut, serum, 3000, 1200, 0);
        sell(stocked, serum, 3500, 1400, 4);

        String path = "$[?(@.productId == '" + serum.getId() + "')]";
        mockMvc.perform(get("/api/public/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".minPriceCents").value(3000))
                .andExpect(jsonPath(path + ".maxPriceCents").value(3500))
                .andExpect(jsonPath(path + ".inStock").value(true))
                .andExpect(jsonPath(path + ".employeeIds.length()").value(2))
                .andExpect(jsonPath("$..costCents").isEmpty())
                .andExpect(jsonPath("$[*].sku").isEmpty());

        mockMvc.perform(get("/api/admin/products").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path.replace("productId", "id") + ".offerings.length()").value(2))
                .andExpect(jsonPath(path.replace("productId", "id") + ".offerings[?(@.employeeId == '" + stocked
                        + "')].costCents").value(1400));
    }

    @Test
    void refusesADuplicateSku() throws Exception {
        String sku = "DUP-" + UUID.randomUUID();
        send(post("/api/admin/products"), admin, Map.of("name", Map.of("en", "Toner"), "sku", sku))
                .andExpect(status().isCreated());

        send(post("/api/admin/products"), admin, Map.of("name", Map.of("en", "Other toner"), "sku", sku))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("sku-taken"));
    }

    @Test
    void storesCatalogTextInBothLanguagesWithFrenchOptional() throws Exception {
        String sku = "BI-" + UUID.randomUUID();
        send(post("/api/admin/products"), admin, Map.of(
                "name", Map.of("en", " Cleanser ", "fr", "Nettoyant"),
                "description", Map.of("en", "Gentle", "fr", " "),
                "sku", sku))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name.en").value("Cleanser"))
                .andExpect(jsonPath("$.name.fr").value("Nettoyant"))
                .andExpect(jsonPath("$.description.en").value("Gentle"))
                .andExpect(jsonPath("$.description.fr").value((Object) null));

        send(post("/api/admin/service-types"), admin, Map.of("name", Map.of("en", " ", "fr", "Massage")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("name.en"));
    }

    @Test
    void adminsSeeEditAndReactivateEmployees() throws Exception {
        UUID id = UUID.randomUUID();
        send(post("/api/admin/employees"), admin, Map.of("id", id, "displayName", "Nio"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(delete("/api/admin/employees/" + id).with(admin)).andExpect(status().isNoContent());

        String path = "$[?(@.id == '" + id + "')]";
        mockMvc.perform(get("/api/admin/employees").with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".active").value(false));
        mockMvc.perform(get("/api/public/employees"))
                .andExpect(jsonPath(path).isEmpty());

        send(put("/api/admin/employees/" + id), admin, Map.of("displayName", "Nio B.", "bio",
                Map.of("en", "Aesthetician", "fr", " Esthéticienne "), "active", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Nio B."))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/api/public/employees"))
                .andExpect(jsonPath(path + ".bio.en").value("Aesthetician"))
                .andExpect(jsonPath(path + ".bio.fr").value("Esthéticienne"));
    }

    @Test
    void employeesWriteTheirBioInEitherLanguage() throws Exception {
        UUID id = UUID.randomUUID();
        JwtRequestPostProcessor employee = keycloakJwt(id, "employee");
        String path = "$[?(@.id == '" + id + "')].bio";

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "bio", Map.of("en", " ", "fr", "Bonjour")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio.fr").value("Bonjour"))
                .andExpect(jsonPath("$.bio.en").value((Object) null));
        mockMvc.perform(get("/api/public/employees"))
                .andExpect(jsonPath(path + ".fr").value("Bonjour"));

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "bio", Map.of("fr", "x".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("bio.fr"));

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "bio", Map.of("en", "", "fr", " ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value((Object) null));
    }

    @Test
    void employeesShareTheirLocationPublicly() throws Exception {
        UUID id = UUID.randomUUID();
        JwtRequestPostProcessor employee = keycloakJwt(id, "employee");
        String path = "$[?(@.id == '" + id + "')].location";

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "location", " 12 rue Principale, Granby "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location").value("12 rue Principale, Granby"));
        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "location", "x".repeat(256)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("location"));
        // admins don't edit it, so saving their form leaves it alone
        send(put("/api/admin/employees/" + id), admin, Map.of("displayName", "Julie R.", "active", true))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/public/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path).value("12 rue Principale, Granby"));
        mockMvc.perform(get("/api/public/employees/" + id + "/offerings"))
                .andExpect(jsonPath("$.employee.location").value("12 rue Principale, Granby"));

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "location", "  "))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/public/employees"))
                .andExpect(jsonPath(path).value((Object) null));
    }

    /** They may hold a door code: only clients who booked see them. */
    @Test
    void employeesLocationDetailsStayOffThePublicSite() throws Exception {
        UUID id = UUID.randomUUID();
        JwtRequestPostProcessor employee = keycloakJwt(id, "employee");

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "locationDetails",
                Map.of("en", " Door code ZQ-4321 \n", "fr", "Le code ZQ-4321")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationDetails.en").value("Door code ZQ-4321"))
                .andExpect(jsonPath("$.locationDetails.fr").value("Le code ZQ-4321"));
        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "locationDetails",
                Map.of("fr", "x".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("locationDetails.fr"));
        for (String path : List.of("/api/public/employees", "/api/public/employees/" + id + "/offerings")) {
            // not hex, so no random id in the body can contain it
            String body = mockMvc.perform(get(path)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body).contains(id.toString()).doesNotContain("ZQ-4321");
        }

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "locationDetails", Map.of("en", "  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationDetails").value((Object) null));
    }

    @Test
    void employeesWriteADisclaimerClientsReadBeforeBooking() throws Exception {
        UUID id = UUID.randomUUID();
        JwtRequestPostProcessor employee = keycloakJwt(id, "employee");
        String offerings = "/api/public/employees/" + id + "/offerings";

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "disclaimer",
                Map.of("en", " I have a cat \n", "fr", "J'ai un chat")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disclaimer.en").value("I have a cat"))
                .andExpect(jsonPath("$.disclaimer.fr").value("J'ai un chat"));
        mockMvc.perform(get(offerings))
                .andExpect(jsonPath("$.employee.disclaimer.en").value("I have a cat"))
                .andExpect(jsonPath("$.employee.disclaimer.fr").value("J'ai un chat"));
        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "disclaimer",
                Map.of("fr", "x".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields[0]").value("disclaimer.fr"));

        send(put("/api/staff/me"), employee, Map.of("displayName", "Julie", "disclaimer", Map.of("en", "  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disclaimer").value((Object) null));
        mockMvc.perform(get(offerings))
                .andExpect(jsonPath("$.employee.disclaimer").value((Object) null));
    }

    @Test
    void clientsKeepTheirOwnProfile() throws Exception {
        JwtRequestPostProcessor client = keycloakJwt(UUID.randomUUID(), "client");

        mockMvc.perform(get("/api/me/profile").with(client))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").doesNotExist());
        send(put("/api/me/profile"), client, Map.of("displayName", "Marie", "phone", "not a phone"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fields[0]").value("phone"));
        send(put("/api/me/profile"), client, Map.of("displayName", "Marie", "phone", "+1 (514) 555-0100"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/me/profile").with(client))
                .andExpect(jsonPath("$.displayName").value("Marie"))
                .andExpect(jsonPath("$.phone").value("+1 (514) 555-0100"));
        mockMvc.perform(get("/api/me/profile").with(keycloakJwt(UUID.randomUUID(), "employee")))
                .andExpect(status().isForbidden());
    }

    @Test
    void errorsCarryACodeToTranslate() throws Exception {
        mockMvc.perform(get("/api/public/employees/" + UUID.randomUUID() + "/offerings"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("employee-not-found"));
        mockMvc.perform(get("/api/public/employees/not-a-uuid/offerings"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-request"));
        send(put("/api/staff/me/availability"), keycloakJwt(UUID.randomUUID(), "employee"),
                List.of(Map.of("dayOfWeek", 1, "startTime", "17:00", "endTime", "09:00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-request"));
    }

    @Test
    void listsAnEmployeesNumberedTreatmentsFirstThenTheRestAlphabetically() throws Exception {
        String suffix = " " + UUID.randomUUID();
        ServiceType zebra = serviceTypes.save(new ServiceType(text("Zebra" + suffix), null, null));
        ServiceType second = serviceTypes.save(new ServiceType(text("Mango" + suffix), null, null));
        ServiceType alpha = serviceTypes.save(new ServiceType(text("Alpha" + suffix), null, null));
        ServiceType first = serviceTypes.save(new ServiceType(text("Yarrow" + suffix), null, null));
        UUID employeeId = UUID.randomUUID();
        offer(employeeId, zebra, 1000, 30);
        offer(employeeId, second, 1000, 30, 2);
        offer(employeeId, alpha, 1000, 30);
        offer(employeeId, first, 1000, 30, 1);

        mockMvc.perform(get("/api/public/employees/" + employeeId + "/offerings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services.length()").value(4))
                .andExpect(jsonPath("$.services[0].serviceTypeId").value(first.getId().toString()))
                .andExpect(jsonPath("$.services[1].serviceTypeId").value(second.getId().toString()))
                .andExpect(jsonPath("$.services[2].serviceTypeId").value(alpha.getId().toString()))
                .andExpect(jsonPath("$.services[3].serviceTypeId").value(zebra.getId().toString()))
                .andExpect(jsonPath("$.services[0].displayOrder").value(1))
                .andExpect(jsonPath("$.services[2].displayOrder").value((Object) null));

        send(put("/api/staff/me/service-offerings/" + alpha.getId()), keycloakJwt(employeeId, "employee"),
                Map.of("priceCents", 1000, "durationMinutes", 30, "displayOrder", 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"));
    }

    @Test
    void adminsMakeATreatmentASubTreatmentOfOthersOneLevelDeep() throws Exception {
        ServiceType facial = serviceTypes.save(new ServiceType(text("Facial " + UUID.randomUUID()), null, null));
        ServiceType peel = serviceTypes.save(new ServiceType(text("Peel " + UUID.randomUUID()), null, null));
        String ledId = id(send(post("/api/admin/service-types"), admin, Map.of(
                "name", Map.of("en", "LED add-on"), "parentIds", List.of(facial.getId(), peel.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentIds.length()").value(2)));

        // leaving parentIds out keeps them; an empty list clears them
        send(put("/api/admin/service-types/" + ledId), admin, Map.of("name", Map.of("en", "LED"), "active", false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentIds.length()").value(2));
        mockMvc.perform(get("/api/admin/service-types").with(admin))
                .andExpect(jsonPath("$[?(@.id == '" + ledId + "')].parentIds[*]").value(
                        org.hamcrest.Matchers.containsInAnyOrder(facial.getId().toString(), peel.getId().toString())))
                .andExpect(jsonPath("$[0].parents").doesNotExist());

        send(put("/api/admin/service-types/" + ledId), admin, Map.of("name", Map.of("en", "LED"),
                "parentIds", List.of(ledId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-parent-service"));
        send(post("/api/admin/service-types"), admin, Map.of("name", Map.of("en", "Ghost"),
                "parentIds", List.of(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-parent-service"));
        send(post("/api/admin/service-types"), admin, Map.of("name", Map.of("en", "Nested"),
                "parentIds", List.of(ledId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("parent-is-sub-treatment"));
        send(put("/api/admin/service-types/" + facial.getId()), admin, Map.of("name", Map.of("en", "Facial"),
                "parentIds", List.of(peel.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("has-sub-treatments"));

        send(put("/api/admin/service-types/" + ledId), admin, Map.of("name", Map.of("en", "LED"),
                "parentIds", List.of()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentIds.length()").value(0));
    }

    @Test
    void showsASubTreatmentOnlyWhenTheEmployeeOffersOneOfItsParents() throws Exception {
        ServiceType facial = serviceTypes.save(new ServiceType(text("Facial " + UUID.randomUUID()), null, null));
        ServiceType peel = serviceTypes.save(new ServiceType(text("Peel " + UUID.randomUUID()), null, null));
        ServiceType led = new ServiceType(text("LED " + UUID.randomUUID()), null, null);
        led.replaceParents(List.of(facial.getId(), peel.getId()));
        serviceTypes.save(led);
        UUID employeeId = UUID.randomUUID();
        offer(employeeId, led, 1500, 15);

        mockMvc.perform(get("/api/public/employees/" + employeeId + "/offerings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services.length()").value(0));

        offer(employeeId, peel, 6000, 45);
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/offerings"))
                .andExpect(jsonPath("$.services.length()").value(2))
                .andExpect(jsonPath("$.services[?(@.serviceTypeId == '" + led.getId() + "')].parentIds.length()")
                        .value(2));
        mockMvc.perform(get("/api/public/services"))
                .andExpect(jsonPath("$[?(@.serviceTypeId == '" + led.getId() + "')].parentIds.length()").value(2));
    }

    private String id(ResultActions result) throws Exception {
        return tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(result.andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    private void offer(UUID employeeId, ServiceType type, int priceCents, int durationMinutes, int displayOrder)
            throws Exception {
        send(put("/api/staff/me/service-offerings/" + type.getId()), keycloakJwt(employeeId, "employee"),
                Map.of("priceCents", priceCents, "durationMinutes", durationMinutes, "displayOrder", displayOrder))
                .andExpect(status().isOk());
    }

    private void offer(UUID employeeId, ServiceType type, int priceCents, int durationMinutes) throws Exception {
        send(put("/api/staff/me/service-offerings/" + type.getId()), keycloakJwt(employeeId, "employee"),
                Map.of("priceCents", priceCents, "durationMinutes", durationMinutes))
                .andExpect(status().isOk());
    }

    private void sell(UUID employeeId, Product product, int priceCents, int costCents, int quantityOnHand)
            throws Exception {
        send(put("/api/staff/me/product-offerings/" + product.getId()), keycloakJwt(employeeId, "employee"),
                Map.of("priceCents", priceCents, "costCents", costCents, "quantityOnHand", quantityOnHand))
                .andExpect(status().isOk());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, JwtRequestPostProcessor auth, Object body)
            throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json(body)).with(auth));
    }

    private static JwtRequestPostProcessor keycloakJwt(UUID subject, String role) {
        return jwt()
                .jwt(token -> token
                        .subject(subject.toString())
                        .claim("preferred_username", role + "-" + subject)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new KeycloakJwtAuthenticationConverter()::authorities);
    }

    private static String json(Object body) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(body);
    }

    private static LocalizedText text(String en) {
        return new LocalizedText(en, null);
    }

}
