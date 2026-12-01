package ru.practicum.shareit.booking;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.H2TestDatabase;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.exception.ValidationException;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.user.User;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

@H2TestDatabase
@SpringBootTest
@Transactional
class BookingPageIntegrationTests {
    @Autowired
    private EntityManager entities;
    @Autowired
    private BookingService bookings;

    @Test
    void appliesOffsetAfterRoleAndStatusFiltersAndBreaksTimeTiesById() {
        User owner = new User(null, "Owner", "Owner@pages.example");
        User renter = new User(null, "Renter", "Renter@pages.example");
        entities.persist(owner);
        entities.persist(renter);
        Item saw = new Item(null, "Saw", "Tool", true, owner);
        entities.persist(saw);
        LocalDateTime start = LocalDateTime.of(2027, 4, 1, 12, 0);
        var oldest = persistBooking(saw, renter, start.minusDays(1), BookingStatus.WAITING);
        var first = persistBooking(saw, renter, start, BookingStatus.WAITING);
        persistBooking(saw, renter, start, BookingStatus.WAITING);
        persistBooking(saw, renter, start.plusDays(1), BookingStatus.REJECTED);
        entities.flush();
        entities.clear();

        var page = bookings.getAllByBooker(renter.getId(), BookingState.WAITING, 1, 2);
        assertThat(page).extracting(BookingDto::id).containsExactly(first.getId(), oldest.getId());
        assertThat(bookings.getAllByOwner(owner.getId(), BookingState.WAITING, 1, 2)).isEqualTo(page);
        assertThat(bookings.getAllByBooker(renter.getId(), BookingState.ALL, 4, 2)).isEmpty();
        assertThatThrownBy(() -> bookings.getAllByOwner(owner.getId(), BookingState.ALL, -1, 1))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> bookings.getAllByBooker(renter.getId(), BookingState.ALL, 0, 0))
                .isInstanceOf(ValidationException.class);
    }

    private Booking persistBooking(Item item, User booker, LocalDateTime start, BookingStatus status) {
        Booking booking = new Booking(null, start, start.plusHours(1), item, booker, status);
        entities.persist(booking);
        return booking;
    }
}
