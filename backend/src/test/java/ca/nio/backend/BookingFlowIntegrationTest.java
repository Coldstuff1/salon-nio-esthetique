package ca.nio.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import ca.nio.backend.model.LocalizedText;
import ca.nio.backend.model.Product;
import ca.nio.backend.model.ServiceType;
import ca.nio.backend.repositories.EmployeeRepository;
import ca.nio.backend.repositories.ProductRepository;
import ca.nio.backend.repositories.ServiceTypeRepository;
import ca.nio.backend.security.KeycloakJwtAuthenticationConverter;

/**
 * End-to-end over HTTP against a real Postgres: employee setup, quoting, booking, overlap and stock guards.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BookingFlowIntegrationTest {

    static final ZoneId ZONE = ZoneId.of("America/Toronto");

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ServiceTypeRepository serviceTypes;
    @Autowired
    ProductRepository products;
    @Autowired
    EmployeeRepository employees;

    UUID employeeId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();
    ServiceType facial;
    Product cream;
    LocalDate monday = LocalDate.now(ZONE).plusWeeks(1).with(TemporalAdjusters.next(DayOfWeek.MONDAY));

    @BeforeEach
    void setUpEmployee() throws Exception {
        facial = serviceTypes.save(new ServiceType(new LocalizedText("Facial", "Soin du visage"), null,
                new LocalizedText("Face", "Visage")));
        cream = products.save(new Product(new LocalizedText("Cream", null), null, "CR-" + UUID.randomUUID()));

        send(put("/api/staff/me/availability"), employee(), List.of(
                Map.of("dayOfWeek", 1, "startTime", "09:00", "endTime", "12:00")))
                .andExpect(status().isOk());
        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60))
                .andExpect(status().isOk());
        send(put("/api/staff/me/product-offerings/" + cream.getId()), employee(),
                Map.of("priceCents", 2500, "costCents", 1500, "quantityOnHand", 3))
                .andExpect(status().isOk());
    }

    @Test
    void quotesAndBooksWithTheEmployeesPrices() throws Exception {
        send(post("/api/public/quote"), null, Map.of("employeeId", employeeId, "serviceIds", List.of(facial.getId()),
                "products", List.of(Map.of("productId", cream.getId(), "quantity", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotalCents").value(13000))
                .andExpect(jsonPath("$.totalDurationMinutes").value(60));

        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", monday.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));

        book(at(10, 0), 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotalCents").value(13000))
                .andExpect(jsonPath("$.endsAt").value(at(11, 0).toString()))
                .andExpect(jsonPath("$.services[0].nameSnapshot.en").value("Facial"))
                .andExpect(jsonPath("$.services[0].nameSnapshot.fr").value("Soin du visage"))
                .andExpect(jsonPath("$.employeeName").value("employee-" + employeeId))
                .andExpect(jsonPath("$.customerName").value("client-" + customerId));

        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/staff/me/schedule").with(employee())
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(jsonPath("$.length()").value(1));
        assertThat(stock()).isEqualTo(1);
    }

    @Test
    void clientsSeeWhereTheEmployeeWorksNow() throws Exception {
        send(put("/api/staff/me"), employee(), Map.of("displayName", "Julie", "location", "12 rue Principale",
                "locationDetails", Map.of("en", "Side door", "fr", "Porte de côté"),
                "disclaimer", Map.of("en", "I have a cat", "fr", "J'ai un chat")))
                .andExpect(status().isOk());
        book(at(9, 0), 0)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeLocation").value("12 rue Principale"))
                .andExpect(jsonPath("$.employeeLocationDetails.en").value("Side door"))
                .andExpect(jsonPath("$.employeeLocationDetails.fr").value("Porte de côté"))
                .andExpect(jsonPath("$.employeeDisclaimer.en").value("I have a cat"))
                .andExpect(jsonPath("$.employeeDisclaimer.fr").value("J'ai un chat"));

        send(put("/api/staff/me"), employee(), Map.of("displayName", "Julie", "location", "40 rue Court"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(jsonPath("$[0].employeeLocation").value("40 rue Court"));
    }

    @Test
    void rejectsOverlappingBooking() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());

        book(at(9, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));
    }

    @Test
    void rejectsBookingOutsideWorkingHours() throws Exception {
        book(at(11, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("outside-working-hours"));
    }

    @Test
    void rejectsMoreStockThanOnHandAndRestoresStockOnCancel() throws Exception {
        book(at(9, 0), 4)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("out-of-stock"))
                .andExpect(jsonPath("$.params.product").value("Cream"));

        String id = com.jayway.jsonpath.JsonPath.read(book(at(9, 0), 3)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        assertThat(stock()).isZero();

        mockMvc.perform(post("/api/bookings/" + id + "/cancel").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stock()).isEqualTo(3);

        // the freed slot can be booked again
        book(at(9, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void theSalonSeesWhyTheCustomerCancelled() throws Exception {
        String id = bookingId(book(at(9, 0), 0));
        send(post("/api/bookings/" + id + "/cancel"), customer(), Map.of("reason", "  Je suis malade \n"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationReason").value("Je suis malade"))
                .andExpect(jsonPath("$.cancelledBy").value("CUSTOMER"));

        mockMvc.perform(get("/api/staff/me/schedule").with(employee())
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(jsonPath("$[0].cancellationReason").value("Je suis malade"))
                .andExpect(jsonPath("$[0].cancelledBy").value("CUSTOMER"));
        mockMvc.perform(get("/api/admin/bookings").with(keycloakJwt(UUID.randomUUID(), "admin"))
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString())
                        .param("employeeId", employeeId.toString()))
                .andExpect(jsonPath("$[0].cancellationReason").value("Je suis malade"))
                .andExpect(jsonPath("$[0].cancelledBy").value("CUSTOMER"));
    }

    @Test
    void theCustomerSeesWhyTheSalonCancelled() throws Exception {
        for (JwtRequestPostProcessor staff : List.of(employee(), keycloakJwt(UUID.randomUUID(), "admin"))) {
            String id = bookingId(book(at(9, 0), 0));
            send(post("/api/bookings/" + id + "/cancel"), staff, Map.of("reason", "Dégât d'eau au salon"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/bookings/mine").with(customer()))
                    .andExpect(jsonPath("$[?(@.id == '" + id + "')].cancellationReason").value("Dégât d'eau au salon"))
                    .andExpect(jsonPath("$[?(@.id == '" + id + "')].cancelledBy").value("SALON"));
        }
    }

    @Test
    void theCancellationReasonIsOptional() throws Exception {
        String withoutBody = bookingId(book(at(9, 0), 0));
        mockMvc.perform(post("/api/bookings/" + withoutBody + "/cancel").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").isEmpty())
                .andExpect(jsonPath("$.cancelledBy").value("CUSTOMER"));

        String blank = bookingId(book(at(9, 0), 0));
        send(post("/api/bookings/" + blank + "/cancel"), customer(), Map.of("reason", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").isEmpty());
    }

    @Test
    void rejectsTooLongACancellationReason() throws Exception {
        String id = bookingId(book(at(9, 0), 0));
        send(post("/api/bookings/" + id + "/cancel"), customer(), Map.of("reason", "a".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"));
        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(jsonPath("$[0].status").value("RESERVED"));

        send(post("/api/bookings/" + id + "/cancel"), customer(), Map.of("reason", "a".repeat(500)))
                .andExpect(status().isOk());
    }

    @Test
    void scheduleShowsTheCustomersContactDetails() throws Exception {
        send(put("/api/me/profile"), customer(), Map.of("displayName", "Marie Tremblay", "phone", "514 555-0199"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("514 555-0199"));
        book(at(9, 0), 0).andExpect(status().isCreated());

        mockMvc.perform(get("/api/staff/me/schedule").with(employee())
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(jsonPath("$[0].customerName").value("Marie Tremblay"))
                .andExpect(jsonPath("$[0].customerPhone").value("514 555-0199"));
    }

    @Test
    void adminsListEveryonesBookings() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());
        JwtRequestPostProcessor admin = keycloakJwt(UUID.randomUUID(), "admin");

        mockMvc.perform(get("/api/admin/bookings").with(admin)
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString())
                        .param("employeeId", employeeId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerId").value(customerId.toString()));
        mockMvc.perform(get("/api/admin/bookings").with(admin)
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.employeeId == '" + employeeId + "')]").exists());
        mockMvc.perform(get("/api/admin/bookings").with(customer())
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientsCannotUseStaffEndpoints() throws Exception {
        mockMvc.perform(get("/api/staff/me").with(customer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeesOnlySeeTheirOwnSchedule() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());

        mockMvc.perform(get("/api/staff/me/schedule").with(keycloakJwt(UUID.randomUUID(), "employee"))
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void capsHowManyUpcomingBookingsAClientHolds() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());
        book(at(10, 0), 0).andExpect(status().isCreated());
        book(at(11, 0), 0).andExpect(status().isCreated());

        book(ZonedDateTime.of(monday.plusWeeks(1), LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("too-many-bookings"))
                .andExpect(jsonPath("$.params.max").value(3));
    }

    @Test
    void onlyBooksWithinTheBookingHorizon() throws Exception {
        LocalDate farMonday = monday.plusWeeks(12);

        book(ZonedDateTime.of(farMonday, LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("too-far-ahead"));
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", farMonday.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void requiresAVerifiedEmailToBook() throws Exception {
        JwtRequestPostProcessor unverified = jwt()
                .jwt(token -> token
                        .subject(customerId.toString())
                        .claim("preferred_username", "client-" + customerId)
                        .claim("email_verified", false)
                        .claim("realm_access", Map.of("roles", List.of("client"))))
                .authorities(new KeycloakJwtAuthenticationConverter()::authorities);

        send(post("/api/bookings"), unverified, Map.of("employeeId", employeeId, "startsAt", at(9, 0),
                "serviceIds", List.of(facial.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("email-not-verified"));
    }

    @Test
    void deactivatedEmployeesLoseAccessToTheirSchedule() throws Exception {
        String id = com.jayway.jsonpath.JsonPath.read(book(at(9, 0), 0)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        mockMvc.perform(delete("/api/admin/employees/" + employeeId).with(keycloakJwt(UUID.randomUUID(), "admin")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/staff/me/schedule").with(employee())
                        .param("from", at(0, 0).toString()).param("to", at(23, 0).toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("employee-inactive"));
        mockMvc.perform(post("/api/bookings/" + id + "/complete").with(employee()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/bookings/" + id + "/cancel").with(employee()))
                .andExpect(status().isForbidden());
        // the client can still cancel their own booking
        mockMvc.perform(post("/api/bookings/" + id + "/cancel").with(customer()))
                .andExpect(status().isOk());
    }

    @Test
    void boundsScheduleRanges() throws Exception {
        mockMvc.perform(get("/api/staff/me/schedule").with(employee())
                        .param("from", at(0, 0).toString())
                        .param("to", at(0, 0).plus(java.time.Duration.ofDays(400)).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid-range"));
    }

    @Test
    void booksASubTreatmentOnlyWithItsParent() throws Exception {
        ServiceType led = new ServiceType(new LocalizedText("LED add-on", null), null, null);
        led.replaceParents(List.of(facial.getId()));
        serviceTypes.save(led);
        send(put("/api/staff/me/service-offerings/" + led.getId()), employee(),
                Map.of("priceCents", 1500, "durationMinutes", 15))
                .andExpect(status().isOk());

        send(post("/api/bookings"), customer(), Map.of("employeeId", employeeId, "startsAt", at(9, 0),
                "serviceIds", List.of(led.getId()), "products", List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("sub-treatment-without-parent"));

        send(post("/api/bookings"), customer(), Map.of("employeeId", employeeId, "startsAt", at(9, 0),
                "serviceIds", List.of(facial.getId(), led.getId()), "products", List.of()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotalCents").value(9500))
                .andExpect(jsonPath("$.endsAt").value(at(10, 15).toString()));
    }

    @Test
    void capsATreatmentAtTheEmployeesDailyLimit() throws Exception {
        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60, "dailyLimit", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceOfferings[0].dailyLimit").value(1));
        ServiceType manicure = serviceTypes.save(new ServiceType(new LocalizedText("Manicure", null), null, null));
        send(put("/api/staff/me/service-offerings/" + manicure.getId()), employee(),
                Map.of("priceCents", 4500, "durationMinutes", 30))
                .andExpect(status().isOk());

        String id = com.jayway.jsonpath.JsonPath.read(book(at(9, 0), 0)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");

        book(at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("daily-limit-reached"))
                .andExpect(jsonPath("$.params.service").value("Facial"));
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", monday.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", monday.plusWeeks(1).toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));
        // other treatments aren't affected
        send(post("/api/bookings"), customer(), Map.of("employeeId", employeeId, "startsAt", at(10, 0),
                "serviceIds", List.of(manicure.getId()), "products", List.of()))
                .andExpect(status().isCreated());

        // cancelling frees the place again
        mockMvc.perform(post("/api/bookings/" + id + "/cancel").with(customer()))
                .andExpect(status().isOk());
        book(at(10, 30), 0).andExpect(status().isCreated());
    }

    @Test
    void refusesATreatmentOutOfStockUntilItsBack() throws Exception {
        String existing = bookingId(book(at(9, 0), 0));
        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60, "outOfStock", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceOfferings[0].outOfStock").value(true));

        // still listed at its price
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/offerings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services[0].priceCents").value(8000))
                .andExpect(jsonPath("$.services[0].outOfStock").value(true));

        send(post("/api/public/quote"), null, Map.of("employeeId", employeeId, "serviceIds", List.of(facial.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("service-out-of-stock"))
                .andExpect(jsonPath("$.params.service").value("Facial"));
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", monday.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("service-out-of-stock"));
        book(at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("service-out-of-stock"));
        staffBook(Map.of("customerId", customerId), at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("service-out-of-stock"));

        // the earlier booking stays
        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(existing))
                .andExpect(jsonPath("$[0].status").value("RESERVED"));

        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceOfferings[0].outOfStock").value(false));
        book(at(10, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void validatesTheDailyLimit() throws Exception {
        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60, "dailyLimit", 0))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"));
    }

    @Test
    void employeesShortenHowFarAheadClientsBook() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());

        setHorizon(employee(), 7)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingHorizonDays").value(7))
                .andExpect(jsonPath("$.defaultBookingHorizonDays").value(90));

        book(at(10, 0), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("too-far-ahead"))
                .andExpect(jsonPath("$.params.days").value(7));
        expectSlots(monday, 0);
        expectPublicHorizon(7);
        // the booking made before the change stays
        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("RESERVED"));
    }

    @Test
    void employeesExtendHowFarAheadClientsBookAndGoBackToTheDefault() throws Exception {
        LocalDate farMonday = monday.plusWeeks(12);
        setHorizon(employee(), 180).andExpect(status().isOk());

        expectSlots(farMonday, 9);
        book(ZonedDateTime.of(farMonday, LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isCreated());

        setHorizon(employee(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingHorizonDays").isEmpty());
        expectPublicHorizon(90);
        expectSlots(farMonday, 0);
        expectSlots(monday, 9);
    }

    @Test
    void theBookingHorizonIsEachEmployeesOwn() throws Exception {
        setHorizon(keycloakJwt(UUID.randomUUID(), "employee"), 7).andExpect(status().isOk());

        expectPublicHorizon(90);
        expectSlots(monday, 9);
    }

    @Test
    void validatesTheBookingHorizon() throws Exception {
        for (int days : new int[] {0, 366}) {
            setHorizon(employee(), days)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("validation"));
        }
    }

    @Test
    void employeesRequireNoticeBeforeABooking() throws Exception {
        workEveryMorning();
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        LocalDate later = tomorrow.plusDays(2);

        setNotice(employee(), 48)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingNoticeHours").value(48));
        expectSlots(tomorrow, 0);
        expectSlots(later, 9);
        book(ZonedDateTime.of(tomorrow, LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("too-soon"))
                .andExpect(jsonPath("$.params.hours").value(48));
        book(ZonedDateTime.of(later, LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isCreated());
        book(Instant.now().minusSeconds(60), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("start-in-past"));

        setNotice(employee(), 0).andExpect(status().isOk());
        expectSlots(tomorrow, 9);
        book(ZonedDateTime.of(tomorrow, LocalTime.of(9, 0), ZONE).toInstant(), 0)
                .andExpect(status().isCreated());
    }

    @Test
    void theNoticeCountsHoursUntilTheStart() throws Exception {
        workEveryMorning();
        Instant start = ZonedDateTime.of(LocalDate.now(ZONE).plusDays(1), LocalTime.of(10, 0), ZONE).toInstant();
        // a minute of slack, so the hour can't tick over while the test runs
        int hoursLeft = (int) Duration.between(Instant.now(), start).minusMinutes(1).toHours();

        setNotice(employee(), hoursLeft + 2).andExpect(status().isOk());
        book(start, 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("too-soon"));

        setNotice(employee(), hoursLeft).andExpect(status().isOk());
        book(start, 0).andExpect(status().isCreated());
    }

    @Test
    void theBookingNoticeIsEachEmployeesOwn() throws Exception {
        workEveryMorning();
        setNotice(keycloakJwt(UUID.randomUUID(), "employee"), 72).andExpect(status().isOk());

        expectSlots(LocalDate.now(ZONE).plusDays(1), 9);
    }

    @Test
    void validatesTheBookingNotice() throws Exception {
        for (Integer hours : new Integer[] {-1, 73, null}) {
            setNotice(employee(), hours)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("validation"));
        }
    }

    @Test
    void clientsLeaveTheCooldownBetweenBookings() throws Exception {
        book(at(10, 0), 0).andExpect(status().isCreated());
        expectSlots(monday, 2);

        // also applies around bookings made before it was set
        setCooldown(employee(), 15)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingCooldownMinutes").value(15));
        expectSlots(monday, 0);
        for (Instant tooClose : List.of(at(9, 0), at(11, 0))) {
            book(tooClose, 0)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("slot-taken"));
        }

        setCooldown(employee(), 0).andExpect(status().isOk());
        book(at(11, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void theCooldownCanRunPastClosing() throws Exception {
        setCooldown(employee(), 60).andExpect(status().isOk());

        expectSlots(monday, 9);
        book(at(11, 0), 0).andExpect(status().isCreated());
        // 9:00 to 10:00 is the only one that ends an hour before 11:00
        expectSlots(monday, 1);
        book(at(9, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void employeesBookIntoTheirOwnCooldown() throws Exception {
        setCooldown(employee(), 30).andExpect(status().isOk());
        book(at(10, 0), 0).andExpect(status().isCreated());

        mockMvc.perform(get("/api/staff/me/slots").with(employee())
                        .param("date", monday.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(jsonPath("$.length()").value(2));
        Map<String, Object> who = Map.of("customerId", customerId);
        staffBook(who, at(11, 0), 0).andExpect(status().isCreated());
        staffBook(who, at(9, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));
    }

    @Test
    void theCooldownOutlastsACompletedBookingButNotACancelledOrMissedOne() throws Exception {
        setCooldown(employee(), 15).andExpect(status().isOk());

        String completed = bookingId(book(at(9, 0), 0));
        mockMvc.perform(post("/api/bookings/" + completed + "/complete").with(employee()))
                .andExpect(status().isOk());
        book(at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));

        String missed = bookingId(book(at(10, 15), 0));
        mockMvc.perform(post("/api/bookings/" + missed + "/no-show").with(employee()))
                .andExpect(status().isOk());
        String cancelled = bookingId(book(at(10, 15), 0));
        mockMvc.perform(post("/api/bookings/" + cancelled + "/cancel").with(customer()))
                .andExpect(status().isOk());
        book(at(11, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void simultaneousBookingsStillLeaveTheCooldown() throws Exception {
        setCooldown(employee(), 15).andExpect(status().isOk());
        mockMvc.perform(get("/api/me").with(customer())).andExpect(status().isOk());

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int week = 0; week < 3; week++) {
                Duration later = Duration.ofDays(7L * week);
                CyclicBarrier together = new CyclicBarrier(2);
                List<Future<Integer>> results = Stream.of(at(9, 0), at(10, 0))
                        .map(start -> pool.submit(() -> {
                            together.await();
                            return book(start.plus(later), 0).andReturn().getResponse().getStatus();
                        }))
                        .toList();
                assertThat(List.of(results.get(0).get(), results.get(1).get()))
                        .containsExactlyInAnyOrder(201, 409);
            }
        }
    }

    @Test
    void theCooldownIsEachEmployeesOwn() throws Exception {
        setCooldown(keycloakJwt(UUID.randomUUID(), "employee"), 240).andExpect(status().isOk());

        book(at(10, 0), 0).andExpect(status().isCreated());
        expectSlots(monday, 2);
    }

    @Test
    void validatesTheCooldown() throws Exception {
        for (Integer minutes : new Integer[] {-1, 241, null}) {
            setCooldown(employee(), minutes)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("validation"));
        }
    }

    @Test
    void employeesBookForACustomerOnFile() throws Exception {
        String name = "Hélène " + UUID.randomUUID();
        send(put("/api/me/profile"), customer(), Map.of("displayName", name, "phone", "(514) 555-0142"))
                .andExpect(status().isOk());

        search(name.replace("Hélène", "helene"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(customerId.toString()))
                .andExpect(jsonPath("$[0].phone").value("(514) 555-0142"));
        search("+1 514-555-0142")
                .andExpect(jsonPath("$[?(@.id == '" + customerId + "')]").exists());
        send(post("/api/staff/me/customers/search"), employee(), Map.of("text", "he"))
                .andExpect(status().isBadRequest());

        staffBook(Map.of("customerId", customerId), at(9, 0), 1)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerName").value(name))
                .andExpect(jsonPath("$.employeeId").value(employeeId.toString()));
        assertThat(stock()).isEqualTo(2);
        mockMvc.perform(get("/api/bookings/mine").with(customer()))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void employeesBookForSomeoneNew() throws Exception {
        staffBook(Map.of("newCustomer", Map.of("displayName", "Line Roy", "phone", "514 555-0100")), at(9, 0), 0)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerName").value("Line Roy"))
                .andExpect(jsonPath("$.customerPhone").value("514 555-0100"));

        staffBook(Map.of("newCustomer", Map.of("displayName", "Line Roy", "phone", " ")), at(10, 0), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.fields[0]").value("newCustomer.phone"));
    }

    @Test
    void employeesNameExactlyOneCustomer() throws Exception {
        staffBook(Map.of(), at(9, 0), 0).andExpect(status().isBadRequest());
        staffBook(Map.of("customerId", UUID.randomUUID(),
                "newCustomer", Map.of("displayName", "Line Roy", "phone", "514 555-0100")), at(9, 0), 0)
                .andExpect(status().isBadRequest());
        staffBook(Map.of("customerId", UUID.randomUUID()), at(9, 0), 0)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("customer-not-found"));
    }

    @Test
    void employeesBookPastTheClientLimits() throws Exception {
        workEveryMorning();
        setNotice(employee(), 72).andExpect(status().isOk());
        setHorizon(employee(), 7).andExpect(status().isOk());
        LocalDate tomorrow = LocalDate.now(ZONE).plusDays(1);
        LocalDate far = tomorrow.plusDays(200);
        mockMvc.perform(get("/api/me").with(customer())).andExpect(status().isOk());

        expectSlots(tomorrow, 0);
        expectSlots(far, 0);
        for (LocalDate date : List.of(tomorrow, far)) {
            mockMvc.perform(get("/api/staff/me/slots").with(employee())
                            .param("date", date.toString()).param("serviceIds", facial.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(9));
            // more than the three upcoming bookings a client can hold
            for (int hour = 9; hour < 12; hour++) {
                staffBook(Map.of("customerId", customerId),
                        ZonedDateTime.of(date, LocalTime.of(hour, 0), ZONE).toInstant(), 0)
                        .andExpect(status().isCreated());
            }
        }
    }

    @Test
    void employeesBookIntoTheirTimeOff() throws Exception {
        mockMvc.perform(get("/api/me").with(customer())).andExpect(status().isOk());
        takeOff(at(9, 0), at(12, 0));

        expectSlots(monday, 0);
        expectStaffSlots(monday, 9);
        book(at(9, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("outside-working-hours"));
        Map<String, Object> who = Map.of("customerId", customerId);
        staffBook(who, at(9, 0), 0).andExpect(status().isCreated());
        staffBook(who, at(9, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));
        staffBook(who, at(11, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("outside-working-hours"));
        // the time off stays for clients
        expectSlots(monday, 0);
    }

    @Test
    void partialTimeOffOnlyBlocksClientsForItsHours() throws Exception {
        takeOff(at(9, 0), at(10, 0));

        expectSlots(monday, 5);
        expectStaffSlots(monday, 9);
        book(at(9, 30), 0).andExpect(status().isConflict());
        book(at(10, 0), 0).andExpect(status().isCreated());
    }

    @Test
    void employeesBookOnWeekdaysTheyDontWork() throws Exception {
        LocalDate sunday = monday.minusDays(1);
        expectStaffSlots(sunday, 9);
        send(put("/api/staff/me/availability"), employee(), List.of(
                Map.of("dayOfWeek", 1, "startTime", "09:00", "endTime", "12:00"),
                Map.of("dayOfWeek", 4, "startTime", "13:00", "endTime", "18:00")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/me").with(customer())).andExpect(status().isOk());

        // from Monday's opening to Thursday's closing
        expectSlots(sunday, 0);
        expectStaffSlots(sunday, 33);
        expectStaffSlots(monday, 9);
        send(post("/api/bookings"), customer(), Map.of("employeeId", employeeId,
                "startsAt", at(sunday, 12), "serviceIds", List.of(facial.getId()), "products", List.of()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("outside-working-hours"));
        Map<String, Object> who = Map.of("customerId", customerId);
        staffBook(who, at(sunday, 12), 0).andExpect(status().isCreated());
        staffBook(who, at(sunday, 17), 0).andExpect(status().isCreated());
        for (int hour : List.of(8, 18)) {
            staffBook(who, at(sunday, hour), 0)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("outside-working-hours"));
        }
    }

    @Test
    void employeesWithoutAnyHoursHaveNoOpenings() throws Exception {
        send(put("/api/staff/me/availability"), employee(), List.of()).andExpect(status().isOk());

        expectStaffSlots(monday, 0);
    }

    @Test
    void employeesStillCantOverbookThemselves() throws Exception {
        send(put("/api/staff/me/service-offerings/" + facial.getId()), employee(),
                Map.of("priceCents", 8000, "durationMinutes", 60, "dailyLimit", 1))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/me").with(customer())).andExpect(status().isOk());
        Map<String, Object> who = Map.of("customerId", customerId);

        staffBook(who, Instant.now().minusSeconds(60), 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("start-in-past"));
        staffBook(who, at(13, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("outside-working-hours"));
        staffBook(who, at(9, 0), 4)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("out-of-stock"));
        staffBook(who, at(9, 0), 0).andExpect(status().isCreated());
        staffBook(who, at(9, 30), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));
        staffBook(who, at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("daily-limit-reached"));
    }

    @Test
    void aRefusedBookingLeavesNoNewCustomer() throws Exception {
        book(at(9, 0), 0).andExpect(status().isCreated());
        String email = email();

        staffBook(newCustomer(email), at(9, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("slot-taken"));
        search(email).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void refusesANewCustomerWhoseEmailIsOnFile() throws Exception {
        String email = email();
        staffBook(newCustomer(email), at(9, 0), 0).andExpect(status().isCreated());

        staffBook(newCustomer(email.toUpperCase()), at(10, 0), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("customer-exists"));
    }

    @Test
    void signingUpWithTheSameVerifiedEmailTakesOverTheBookings() throws Exception {
        String email = email();
        staffBook(newCustomer(email), at(9, 0), 0).andExpect(status().isCreated());

        // anyone can type an address; only a verified one proves who they are
        UUID stranger = UUID.randomUUID();
        mockMvc.perform(get("/api/me").with(client(stranger, email, false))).andExpect(status().isOk());
        mockMvc.perform(get("/api/bookings/mine").with(client(stranger, email, false)))
                .andExpect(jsonPath("$.length()").value(0));

        JwtRequestPostProcessor owner = client(customerId, email.toUpperCase(), true);
        mockMvc.perform(get("/api/me").with(owner)).andExpect(status().isOk());
        mockMvc.perform(get("/api/bookings/mine").with(owner))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerId").value(customerId.toString()));
        mockMvc.perform(get("/api/me/profile").with(owner))
                .andExpect(jsonPath("$.phone").value("514 555-0100"));
        search(email).andExpect(jsonPath("$[?(@.displayName == 'Line Roy')]").isEmpty());
    }

    private static String email() {
        return "line-" + UUID.randomUUID() + "@example.com";
    }

    private static Map<String, Object> newCustomer(String email) {
        return Map.of("newCustomer", Map.of("displayName", "Line Roy", "phone", "514 555-0100", "email", email));
    }

    private ResultActions search(String text) throws Exception {
        return send(post("/api/staff/me/customers/search"), employee(), Map.of("text", text))
                .andExpect(status().isOk());
    }

    /** @param who the {@code customerId} or {@code newCustomer} part of the request */
    private ResultActions staffBook(Map<String, Object> who, Instant startsAt, int creams) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>(who);
        body.put("startsAt", startsAt);
        body.put("serviceIds", List.of(facial.getId()));
        body.put("products", creams == 0 ? List.of()
                : List.of(Map.of("productId", cream.getId(), "quantity", creams)));
        return send(post("/api/staff/me/bookings"), employee(), body);
    }

    private static JwtRequestPostProcessor client(UUID subject, String email, boolean verified) {
        return jwt()
                .jwt(token -> token
                        .subject(subject.toString())
                        .claim("preferred_username", "client-" + subject)
                        .claim("email", email)
                        .claim("email_verified", verified)
                        .claim("realm_access", Map.of("roles", List.of("client"))))
                .authorities(new KeycloakJwtAuthenticationConverter()::authorities);
    }

    /** Opens 9:00 to 12:00 every day, for tests that book in the next few days. */
    private void workEveryMorning() throws Exception {
        send(put("/api/staff/me/availability"), employee(), IntStream.rangeClosed(1, 7)
                .mapToObj(day -> Map.of("dayOfWeek", day, "startTime", "09:00", "endTime", "12:00"))
                .toList())
                .andExpect(status().isOk());
    }

    private ResultActions setNotice(JwtRequestPostProcessor auth, Integer hours) throws Exception {
        return send(put("/api/staff/me/booking-notice"), auth, java.util.Collections.singletonMap("hours", hours));
    }

    private ResultActions setCooldown(JwtRequestPostProcessor auth, Integer minutes) throws Exception {
        return send(put("/api/staff/me/booking-cooldown"), auth,
                java.util.Collections.singletonMap("minutes", minutes));
    }

    private static String bookingId(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.id");
    }

    private ResultActions setHorizon(JwtRequestPostProcessor auth, Integer days) throws Exception {
        return send(put("/api/staff/me/booking-horizon"), auth, java.util.Collections.singletonMap("days", days));
    }

    private static Instant at(LocalDate date, int hour) {
        return ZonedDateTime.of(date, LocalTime.of(hour, 0), ZONE).toInstant();
    }

    private void takeOff(Instant startsAt, Instant endsAt) throws Exception {
        send(post("/api/staff/me/time-off"), employee(), Map.of("startsAt", startsAt, "endsAt", endsAt))
                .andExpect(status().isCreated());
    }

    /** What the employee can book for customers. */
    private void expectStaffSlots(LocalDate date, int count) throws Exception {
        mockMvc.perform(get("/api/staff/me/slots").with(employee())
                        .param("date", date.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(count));
    }

    private void expectSlots(LocalDate date, int count) throws Exception {
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/slots")
                        .param("date", date.toString()).param("serviceIds", facial.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(count));
    }

    private void expectPublicHorizon(int days) throws Exception {
        mockMvc.perform(get("/api/public/employees/" + employeeId + "/offerings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingHorizonDays").value(days));
    }

    private ResultActions book(Instant startsAt, int creams) throws Exception {
        List<Map<String, Object>> selection = creams == 0 ? List.of()
                : List.of(Map.of("productId", cream.getId(), "quantity", creams));
        return send(post("/api/bookings"), customer(), Map.of("employeeId", employeeId, "startsAt", startsAt,
                "serviceIds", List.of(facial.getId()), "products", selection));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               JwtRequestPostProcessor auth, Object body) throws Exception {
        request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        return mockMvc.perform(auth == null ? request : request.with(auth));
    }

    private int stock() {
        return employees.findById(employeeId).orElseThrow().productOffering(cream.getId()).orElseThrow()
                .quantityOnHand();
    }

    private Instant at(int hour, int minute) {
        return ZonedDateTime.of(monday, LocalTime.of(hour, minute), ZONE).toInstant();
    }

    private JwtRequestPostProcessor employee() {
        return keycloakJwt(employeeId, "employee");
    }

    private JwtRequestPostProcessor customer() {
        return keycloakJwt(customerId, "client");
    }

    private static JwtRequestPostProcessor keycloakJwt(UUID subject, String role) {
        return jwt()
                .jwt(token -> token
                        .subject(subject.toString())
                        .claim("preferred_username", role + "-" + subject)
                        .claim("email_verified", true)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new KeycloakJwtAuthenticationConverter()::authorities);
    }

    private static String json(Object body) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(body);
    }

}
