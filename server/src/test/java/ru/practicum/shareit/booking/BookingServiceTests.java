package ru.practicum.shareit.booking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequestDto;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.exception.ValidationException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    @Mock
    private BookingRepository bookings;
    @Mock
    private UserRepository users;
    @Mock
    private ItemRepository items;
    private BookingService service;

    private final User owner = new User(1L, "Owner", "o@example.org");
    private final User renter = new User(2L, "Renter", "r@example.org");
    private final Item item = new Item(3L, "Saw", "Hand saw", true, owner);
    private final Booking booking = new Booking(4L, NOW.plusHours(1), NOW.plusHours(2), item, renter,
            BookingStatus.WAITING);
    private final BookingRequestDto request = new BookingRequestDto(3L, booking.getStart(), booking.getEnd());

    @BeforeEach
    void setUp() {
        service = new BookingServiceImpl(bookings, users, items, CLOCK);
    }

    @Test
    void createsWaitingBookingForAvailableItem() {
        when(users.findById(2L)).thenReturn(Optional.of(renter));
        when(items.findForUpdate(3L)).thenReturn(Optional.of(item));
        when(bookings.save(any())).thenAnswer(call -> call.getArgument(0));
        BookingDto dto = service.create(2, request);
        assertThat(dto.status()).isEqualTo(BookingStatus.WAITING);
        assertThat(dto.booker().id()).isEqualTo(2);
        assertThat(dto.item().name()).isEqualTo("Saw");
    }

    @Test
    void requiresExistingBookerAndItem() {
        assertThatThrownBy(() -> service.create(2, request)).isInstanceOf(NotFoundException.class);
        when(users.findById(2L)).thenReturn(Optional.of(renter));
        assertThatThrownBy(() -> service.create(2, request)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(bookings);
    }

    @Test
    void refusesOwnOrUnavailableItem() {
        when(items.findForUpdate(3L)).thenReturn(Optional.of(item));
        when(users.findById(1L)).thenReturn(Optional.of(owner));
        assertThatThrownBy(() -> service.create(1, request)).isInstanceOf(ValidationException.class);
        item.setAvailable(false);
        when(users.findById(2L)).thenReturn(Optional.of(renter));
        assertThatThrownBy(() -> service.create(2, request)).isInstanceOf(ValidationException.class);
        verifyNoInteractions(bookings);
    }

    @ParameterizedTest
    @CsvSource({"0,2", "-1,1", "1,1", "2,1"})
    void refusesInvalidInterval(int start, int end) {
        when(users.findById(2L)).thenReturn(Optional.of(renter));
        when(items.findForUpdate(3L)).thenReturn(Optional.of(item));
        var dates = new BookingRequestDto(3L, NOW.plusHours(start), NOW.plusHours(end));
        assertThatThrownBy(() -> service.create(2, dates)).isInstanceOf(ValidationException.class);
        verifyNoInteractions(bookings);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ownerProcessesWaitingBookingOnlyOnce(boolean approve) {
        allowOwnerDecision();
        BookingStatus status = approve ? BookingStatus.APPROVED : BookingStatus.REJECTED;
        assertThat(service.approve(1, 4, approve).status()).isEqualTo(status);
        assertThatThrownBy(() -> service.approve(1, 4, !approve)).isInstanceOf(ValidationException.class);
        assertThat(booking.getStatus()).isEqualTo(status);
    }

    @Test
    void overlappingApprovedRentalPreventsApproval() {
        allowOwnerDecision();
        when(bookings.existsByItemIdAndStatusAndStartLessThanAndEndGreaterThan(3L, BookingStatus.APPROVED,
                booking.getEnd(), booking.getStart())).thenReturn(true);
        assertThatThrownBy(() -> service.approve(1, 4, true)).isInstanceOf(ValidationException.class);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.WAITING);
    }

    @Test
    void onlyOwnerMayDecideAndOnlyPartiesMayRead() {
        when(users.existsById(2L)).thenReturn(true);
        when(bookings.findItemId(4L)).thenReturn(Optional.of(3L));
        when(items.findForUpdate(3L)).thenReturn(Optional.of(item));
        assertThatThrownBy(() -> service.approve(2, 4, true)).isInstanceOf(ForbiddenException.class);
        when(users.existsById(9L)).thenReturn(true);
        when(bookings.findById(4L)).thenReturn(Optional.of(booking));
        assertThatThrownBy(() -> service.getById(9, 4)).isInstanceOf(NotFoundException.class);
        assertThat(service.getById(2, 4).id()).isEqualTo(4);
        when(users.existsById(1L)).thenReturn(true);
        assertThat(service.getById(1, 4).id()).isEqualTo(4);
    }

    @ParameterizedTest
    @EnumSource(BookingState.class)
    void passesFilterRoleOffsetAndTimeToRepository(BookingState state) {
        when(users.existsById(2L)).thenReturn(true);
        when(bookings.findForUser(2, false, state.name(), NOW, 3, 2)).thenReturn(List.of(booking));
        assertThat(service.getAllByBooker(2, state, 3, 2)).extracting(BookingDto::id).containsExactly(4L);
        assertThat(service.getAllByOwner(2, state, 3, 2)).isEmpty();
        verify(bookings).findForUser(2, true, state.name(), NOW, 3, 2);
    }

    private void allowOwnerDecision() {
        when(users.existsById(1L)).thenReturn(true);
        when(bookings.findItemId(4L)).thenReturn(Optional.of(3L));
        when(items.findForUpdate(3L)).thenReturn(Optional.of(item));
        when(bookings.findById(4L)).thenReturn(Optional.of(booking));
    }
}
