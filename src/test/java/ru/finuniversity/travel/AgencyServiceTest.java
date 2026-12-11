package ru.finuniversity.travel;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AgencyServiceTest {
    private final TourRepository tours = mock(TourRepository.class);
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final Instant now = Instant.parse("2026-12-11T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final AgencyService agency = new AgencyService(tours, bookings, accounts, clock);
    private final Tour tour = new Tour();
    private final Account client = new Account("client", "Клиент", "hash", Role.CLIENT);

    @BeforeEach
    void setup() {
        tour.id = 1L;
        tour.departure = LocalDate.of(2027, 1, 2);
        tour.capacity = 5;
        tour.price = new BigDecimal("7500.00");
        client.id = 2L;
        when(tours.lock(1L)).thenReturn(Optional.of(tour));
        when(accounts.findByLogin("client")).thenReturn(Optional.of(client));
        when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void applicationStoresTheOriginalPrice() {
        Booking application = agency.apply(1, "client", 2);
        assertThat(application.total).isEqualByComparingTo("15000.00");
        assertThat(application.status).isEqualTo(BookingStatus.PENDING);
        assertThat(application.createdAt).isEqualTo(now);
        assertThat(application.account).isSameAs(client);
    }

    @Test
    void invalidGroupSizesAndDepartedToursAreRejected() {
        when(bookings.travelersWithStatus(1L, BookingStatus.CONFIRMED)).thenReturn(4L);
        assertThatThrownBy(() -> agency.apply(1, "client", 2)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> agency.apply(1, "client", 0)).isInstanceOf(BusinessException.class);
        tour.departure = LocalDate.of(2026, 12, 10);
        assertThatThrownBy(() -> agency.apply(1, "client", 1)).hasMessage("Дата выезда уже прошла");
        verify(bookings, never()).save(any());
    }

    @Test
    void tourRemainsBookableOnDepartureDay() {
        tour.departure = LocalDate.now(clock);
        assertThat(agency.hasDeparted(tour)).isFalse();
        assertThat(agency.apply(1, "client", 1).status).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void duplicateActiveRequestIsRejected() {
        when(bookings.existsByTourIdAndAccountIdAndStatusIn(1L, 2L,
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED))).thenReturn(true);
        assertThatThrownBy(() -> agency.apply(1, "client", 1)).hasMessageContaining("активная заявка");
    }

    @Test
    void cancelledBookingCannotBeConfirmed() {
        Booking booking = existingBooking(2);
        agency.cancel(9, "client");
        assertThat(booking.status).isEqualTo(BookingStatus.CANCELLED);
        assertThatThrownBy(() -> agency.decide(9, BookingStatus.CONFIRMED)).hasMessageContaining("уже принято");
    }

    @Test
    void workflowRecordsDecisionTimeAndChecksAvailableSeats() {
        Booking booking = existingBooking(2);
        when(bookings.travelersWithStatus(1L, BookingStatus.CONFIRMED)).thenReturn(4L, 3L);
        assertThatThrownBy(() -> agency.decide(9, BookingStatus.CONFIRMED)).hasMessageContaining("не хватает");
        agency.decide(9, BookingStatus.CONFIRMED);
        assertThat(booking.status).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.processedAt).isEqualTo(now);
    }

    @Test
    void savingTourTrimsTextAndChecksHistoricalDates() {
        TourForm form = new TourForm(" Название ", " Казань ", " Описание ", tour.departure, 2, tour.price, 5);
        agency.saveTour(null, form);
        ArgumentCaptor<Tour> saved = ArgumentCaptor.forClass(Tour.class);
        verify(tours).save(saved.capture());
        assertThat(saved.getValue().title).isEqualTo("Название");
        assertThat(saved.getValue().destination).isEqualTo("Казань");
        TourForm past = new TourForm("Тур", "Казань", "Описание", tour.departure.minusMonths(3), 2, tour.price, 5);
        assertThatThrownBy(() -> agency.saveTour(null, past)).hasMessageContaining("в прошлом");
    }

    @Test
    void relatedBookingsPreventDeletingOrMovingTours() {
        when(bookings.existsByTourId(1L)).thenReturn(true);
        assertThatThrownBy(() -> agency.deleteTour(1)).isInstanceOf(BusinessException.class);
        TourForm changed = new TourForm("Тур", "Казань", "Описание", tour.departure.plusDays(1), 2, tour.price, 5);
        assertThatThrownBy(() -> agency.saveTour(1L, changed)).hasMessageContaining("уже есть заявки");
        verify(tours, never()).delete(any(Tour.class));
    }

    @Test
    void statisticsUseTheElapsedTimeBetweenSubmissionAndDecision() {
        Booking booking = new Booking(tour, client, 1, now.minusSeconds(1200));
        booking.processedAt = now;
        when(bookings.findByProcessedAtIsNotNull()).thenReturn(List.of(booking));
        assertThat(agency.statistics().minutes()).isEqualTo(20);
    }

    private Booking existingBooking(int travelers) {
        Booking booking = new Booking(tour, client, travelers, now);
        when(bookings.findTourId(9)).thenReturn(Optional.of(1L));
        when(bookings.findById(9L)).thenReturn(Optional.of(booking));
        return booking;
    }
}

