package ru.finuniversity.travel;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AgencyIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired TourRepository tours;
    @Autowired BookingRepository bookings;
    @Autowired AccountRepository accounts;
    @Autowired AgencyService agency;
    @Autowired PasswordEncoder encoder;
    private Account client;
    private Account other;
    private Tour tour;

    @BeforeEach
    void fixture() {
        bookings.deleteAllInBatch();
        tours.deleteAllInBatch();
        accounts.deleteAllInBatch();
        client = saveAccount("client", Role.CLIENT);
        other = saveAccount("other", Role.CLIENT);
        saveAccount("manager", Role.MANAGER);
        saveAccount("admin", Role.ADMIN);
        agency.saveTour(null, new TourForm("Поездка в Казань", "Казань", "Экскурсия по городу",
                LocalDate.now().plusDays(20), 2, new BigDecimal("18900"), 3));
        tour = tours.findAll().getFirst();
    }

    @Test
    void visitorsCanRegisterThenBrowseButCannotEnterStaffSections() throws Exception {
        mvc.perform(get("/tours")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(post("/register").with(csrf()).param("login", "a")
                .param("displayName", "").param("password", "short"))
                .andExpect(status().isOk()).andExpect(view().name("register"));
        mvc.perform(post("/register").with(csrf()).param("login", "Traveler")
                .param("displayName", "Турист").param("password", "test-pass-123"))
                .andExpect(redirectedUrl("/login"));
        Account account = accounts.findByLogin("traveler").orElseThrow();
        assertThat(account.role).isEqualTo(Role.CLIENT);
        assertThat(account.passwordHash).isNotEqualTo("test-pass-123");
        mvc.perform(post("/register").with(csrf()).param("login", "traveler")
                .param("displayName", "Турист").param("password", "test-pass-123"))
                .andExpect(status().isOk()).andExpect(view().name("register"));

        MockHttpSession session = login("traveler");
        mvc.perform(get("/tours").session(session).param("q", "каз").param("budget", "20000").param("sort", "price"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString(tour.title)));
        mvc.perform(get("/tours").session(session).param("q", "нет совпадений"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("туров нет")));
        mvc.perform(get("/staff/bookings").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/about").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("https://github.com/gothuss")))
                .andExpect(content().string(containsString("Опыт работы с технологиями")))
                .andExpect(content().string(containsString("Завершение разработки")));
        mvc.perform(get("/tours/99999").session(session)).andExpect(status().isNotFound());
        mvc.perform(get("/tours").session(session).param("from", "oops")).andExpect(status().isBadRequest());
        mvc.perform(get("/tours").session(session).param("budget", "-100")).andExpect(status().isBadRequest());
        mvc.perform(get("/").session(session)).andExpect(redirectedUrl("/tours"));
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void bookingWorkflowAndOwnershipAreEnforced() throws Exception {
        MockHttpSession session = login("client");
        mvc.perform(get("/tours/{id}", tour.id).session(session)).andExpect(status().isOk());
        mvc.perform(post("/tours/{id}/apply", tour.id).session(session).param("travelers", "2"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/tours/{id}/apply", tour.id).session(session).with(csrf()).param("travelers", "2"))
                .andExpect(redirectedUrl("/my/bookings"));
        mvc.perform(post("/tours/{id}/apply", tour.id).session(session).with(csrf()).param("travelers", "2"))
                .andExpect(redirectedUrl("/tours/" + tour.id));
        long id = bookings.findAll().getFirst().id;
        mvc.perform(get("/my/bookings").session(session)).andExpect(status().isOk());
        mvc.perform(post("/my/bookings/{id}/cancel", id).session(login("other")).with(csrf()))
                .andExpect(status().isNotFound());
        MockHttpSession manager = login("manager");
        mvc.perform(get("/staff/bookings").session(manager).param("status", "PENDING")).andExpect(status().isOk());
        mvc.perform(post("/staff/bookings/{id}/decision", id).session(manager).with(csrf())
                .param("decision", "CONFIRMED")).andExpect(redirectedUrl("/staff/bookings"));
        assertThat(bookings.findById(id).orElseThrow().status).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(agency.seats(tour)).isEqualTo(1);
        mvc.perform(post("/staff/bookings/{id}/decision", id).session(manager).with(csrf())
                .param("decision", "CONFIRMED")).andExpect(flash().attributeExists("problem"));
        mvc.perform(post("/staff/tours/{id}/delete", tour.id).session(manager).with(csrf()))
                .andExpect(flash().attributeExists("problem"));
        mvc.perform(post("/my/bookings/{id}/cancel", id).session(session).with(csrf()))
                .andExpect(redirectedUrl("/my/bookings"));
        assertThat(agency.seats(tour)).isEqualTo(3);
        mvc.perform(get("/staff/statistics").session(manager)).andExpect(status().isOk());
    }

    @Test
    void bookingFormRespectsAvailableSeatsAndDepartureDate() throws Exception {
        MockHttpSession session = login("client");
        mvc.perform(get("/tours/{id}", tour.id).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("max=\"3\"")))
                .andExpect(content().string(containsString("Подать заявку")));

        tour.departure = LocalDate.now().minusDays(1);
        tours.save(tour);
        mvc.perform(get("/tours/{id}", tour.id).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Дата выезда прошла.")))
                .andExpect(content().string(not(containsString("Подать заявку"))));
        mvc.perform(post("/tours/{id}/apply", tour.id).session(session).with(csrf()).param("travelers", "1"))
                .andExpect(redirectedUrl("/tours/" + tour.id))
                .andExpect(flash().attribute("problem", "Дата выезда уже прошла"));
        assertThat(bookings.count()).isZero();
    }

    @Test
    void managersCanRejectApplicationsAndKeepConfirmedCapacity() throws Exception {
        Booking confirmed = agency.apply(tour.id, client.login, 2);
        Booking pending = agency.apply(tour.id, other.login, 1);
        agency.decide(confirmed.id, BookingStatus.CONFIRMED);

        MockHttpSession manager = login("manager");
        mvc.perform(post("/staff/tours/{id}", tour.id).session(manager).with(csrf())
                .param("title", tour.title).param("destination", tour.destination).param("description", tour.description)
                .param("departure", tour.departure.toString()).param("nights", "2")
                .param("price", "18900").param("capacity", "1"))
                .andExpect(status().isOk()).andExpect(view().name("tour-form"))
                .andExpect(content().string(containsString("Вместимость меньше числа подтверждённых мест")));
        assertThat(tours.findById(tour.id).orElseThrow().capacity).isEqualTo(3);

        mvc.perform(post("/staff/bookings/{id}/decision", pending.id).session(manager).with(csrf())
                .param("decision", "REJECTED")).andExpect(redirectedUrl("/staff/bookings"));
        assertThat(bookings.findById(pending.id).orElseThrow().status).isEqualTo(BookingStatus.REJECTED);
        mvc.perform(post("/my/bookings/{id}/cancel", pending.id).session(login("other")).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Заявка уже закрыта")));
        assertThat(agency.seats(tour)).isEqualTo(1);
    }

    @Test
    void catalogKeepsHistoryForStaffAndSupportsDateFilters() throws Exception {
        Tour past = new Tour();
        past.title = "Прошедшая поездка";
        past.searchTitle = "прошедшая поездка";
        past.destination = tour.destination;
        past.searchDestination = tour.searchDestination;
        past.description = tour.description;
        past.departure = LocalDate.now().minusDays(1);
        past.nights = 2;
        past.price = tour.price;
        past.capacity = 3;
        tours.save(past);

        MockHttpSession manager = login("manager");
        mvc.perform(get("/tours").session(manager).param("sort", "title"))
                .andExpect(status().isOk()).andExpect(content().string(containsString(past.title)));
        mvc.perform(get("/tours").session(manager).param("from", tour.departure.toString()))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString(past.title))));
        MockHttpSession session = login("client");
        mvc.perform(get("/tours").session(session).param("from", past.departure.toString()))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString(past.title))));
        mvc.perform(get("/tours").session(session).param("from", tour.departure.plusDays(1).toString()))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString(tour.title))));
    }

    @Test
    void staffCanCreateEditAndDeleteToursWhileValidationPreservesInput() throws Exception {
        MockHttpSession manager = login("manager");
        mvc.perform(get("/staff/tours/new").session(manager)).andExpect(status().isOk());
        mvc.perform(get("/staff/tours/{id}/edit", tour.id).session(manager)).andExpect(status().isOk());
        mvc.perform(post("/staff/tours").session(manager).with(csrf()).param("title", ""))
                .andExpect(status().isOk()).andExpect(view().name("tour-form"));
        mvc.perform(post("/staff/tours").session(manager).with(csrf())
                .param("title", "Маршрут").param("destination", "Сочи").param("description", "Море")
                .param("departure", tour.departure.toString()).param("nights", "3")
                .param("price", "20000").param("capacity", "15")).andExpect(redirectedUrl("/tours"));
        assertThat(tours.count()).isEqualTo(2);
        mvc.perform(post("/staff/tours/{id}", tour.id).session(manager).with(csrf())
                .param("title", "После изменения").param("destination", "Казань").param("description", "Экскурсия")
                .param("departure", tour.departure.toString()).param("nights", "4")
                .param("price", "21000").param("capacity", "3")).andExpect(redirectedUrl("/tours"));
        assertThat(tours.findById(tour.id).orElseThrow().title).isEqualTo("После изменения");
        mvc.perform(post("/staff/tours/{id}/delete", tour.id).session(manager).with(csrf()))
                .andExpect(redirectedUrl("/tours"));
        assertThat(tours.existsById(tour.id)).isFalse();
    }

    @Test
    void roleChangeRevokesPreviousSessionAndRestrictsAdminSection() throws Exception {
        MockHttpSession clientSession = login("client");
        MockHttpSession admin = login("admin");
        mvc.perform(get("/admin/users").session(login("manager"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").session(admin)).andExpect(status().isOk());
        long adminId = accounts.findByLogin("admin").orElseThrow().id;
        mvc.perform(post("/admin/users/{id}/role", adminId).session(admin).with(csrf())
                .param("role", "CLIENT")).andExpect(flash().attributeExists("problem"));
        mvc.perform(post("/admin/users/{id}/role", client.id).session(admin).with(csrf())
                .param("role", "MANAGER")).andExpect(redirectedUrl("/admin/users"));
        mvc.perform(get("/tours").session(clientSession)).andExpect(status().is3xxRedirection());
        mvc.perform(get("/staff/bookings").session(login("client"))).andExpect(status().isOk());
    }

    @Test
    void simultaneousDecisionsCannotOversellTheSameTour() throws Exception {
        Booking first = agency.apply(tour.id, client.login, 2);
        Booking second = agency.apply(tour.id, other.login, 2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            var one = threads.submit(() -> confirmAfter(start, first.id));
            var two = threads.submit(() -> confirmAfter(start, second.id));
            start.countDown();
            assertThat(one.get(10, TimeUnit.SECONDS)).isNotEqualTo(two.get(10, TimeUnit.SECONDS));
        }
        assertThat(bookings.countByStatus(BookingStatus.CONFIRMED)).isEqualTo(1);
        assertThat(agency.seats(tour)).isEqualTo(1);
    }

    private boolean confirmAfter(CountDownLatch start, long id) throws InterruptedException {
        start.await();
        try {
            agency.decide(id, BookingStatus.CONFIRMED);
            return true;
        } catch (BusinessException exception) {
            assertThat(exception).hasMessageContaining("не хватает");
            return false;
        }
    }

    private MockHttpSession login(String username) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").with(csrf())
                .param("username", username).param("password", "test-pass-123"))
                .andExpect(redirectedUrl("/tours")).andReturn().getRequest().getSession(false);
    }

    private Account saveAccount(String login, Role role) {
        return accounts.save(new Account(login, login, encoder.encode("test-pass-123"), role));
    }
}

