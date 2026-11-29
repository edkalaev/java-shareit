package ru.practicum.shareit.item;

import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.shareit.booking.Booking;
import ru.practicum.shareit.booking.BookingRepository;
import ru.practicum.shareit.booking.BookingStatus;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.exception.ValidationException;
import ru.practicum.shareit.item.dto.CommentRequestDto;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.dto.ItemWithBookingsDto;
import ru.practicum.shareit.item.model.Comment;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.ItemRequest;
import ru.practicum.shareit.request.ItemRequestRepository;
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
class ItemServiceTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    @Mock
    private UserRepository users;
    @Mock
    private ItemRepository items;
    @Mock
    private BookingRepository bookings;
    @Mock
    private CommentRepository comments;
    @Mock
    private ItemRequestRepository requests;
    @Mock
    private Validator validator;
    private ItemService service;
    private final User owner = new User(1L, "Owner", "o@example.org");
    private final User renter = new User(2L, "Renter", "r@example.org");
    private final Item saw = new Item(3L, "Saw", "Tool", true, owner);

    @BeforeEach
    void setUp() {
        service = new ItemServiceImpl(users, items, bookings, comments, requests, validator, CLOCK);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createsUnavailableItemWithOptionalRequest(boolean linked) {
        Long requestId = linked ? 4L : null;
        when(users.findForUpdate(1L)).thenReturn(Optional.of(owner));
        if (linked) {
            when(requests.findById(4L)).thenReturn(Optional.of(new ItemRequest(4L, "Need saw", renter, NOW)));
        }
        when(items.save(any(Item.class))).thenAnswer(call -> {
            Item item = call.getArgument(0);
            assertThat(item.getId()).isNull();
            assertThat(item.getOwner()).isSameAs(owner);
            item.setId(3L);
            return item;
        });
        ItemDto result = service.create(1, new ItemDto(99L, "Saw", "Tool", false, requestId));
        assertThat(result.getId()).isEqualTo(3);
        assertThat(result.getAvailable()).isFalse();
        assertThat(result.getRequestId()).isEqualTo(requestId);
        if (!linked) {
            verifyNoInteractions(requests);
        }
    }

    @Test
    void rejectsMissingRequestBeforeSaving() {
        when(users.findForUpdate(1L)).thenReturn(Optional.of(owner));
        assertThatThrownBy(() -> service.create(1, new ItemDto(null, "Saw", "Tool", true, 9L)))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(items);
    }

    @Test
    void onlyOwnerCanPatchAvailabilityIndependently() {
        when(items.findForUpdate(3L)).thenReturn(Optional.of(saw));
        var changes = new ItemDto(null, null, null, false, null);
        assertThatThrownBy(() -> service.update(2, 3, changes)).isInstanceOf(NotFoundException.class);
        assertThat(saw.getAvailable()).isTrue();
        ItemDto result = service.update(1, 3, changes);
        assertThat(result.getAvailable()).isFalse();
        assertThat(result.getName()).isEqualTo("Saw");
        assertThat(result.getDescription()).isEqualTo("Tool");
    }

    @Test
    void blankSearchSkipsQueryAndNonblankSearchUsesAvailableItemQuery() {
        assertThat(service.search("  ")).isEmpty();
        verifyNoInteractions(items);
        when(items.searchAvailable("sAW")).thenReturn(List.of(saw));
        assertThat(service.search("sAW")).extracting(ItemDto::getName).containsExactly("Saw");
    }

    @Test
    void ownerSeesNearestBookingsAndVisitorsSeeComments() {
        when(users.existsById(1L)).thenReturn(true);
        when(items.findAllByOwnerIdOrderById(1)).thenReturn(List.of(saw));
        when(items.findById(3L)).thenReturn(Optional.of(saw));
        when(comments.findAllByItemIdInOrderByCreatedAscIdAsc(List.of(3L))).thenReturn(List.of(
                new Comment(5L, "Nice", saw, renter, NOW)));
        when(bookings.findNearestApprovedBookings(List.of(3L), NOW)).thenReturn(List.of(
                new Booking(6L, NOW, NOW.plusHours(1), saw, renter, BookingStatus.APPROVED),
                new Booking(7L, NOW.plusHours(2), NOW.plusHours(3), saw, renter, BookingStatus.APPROVED)));
        ItemWithBookingsDto visible = service.getAllByOwner(1).getFirst();
        assertThat(visible.lastBooking().id()).isEqualTo(6);
        assertThat(visible.nextBooking().id()).isEqualTo(7);
        ItemWithBookingsDto visitor = service.getById(3, 2L);
        assertThat(visitor.comments().getFirst().authorName()).isEqualTo("Renter");
        assertThat(visitor.lastBooking()).isNull();
        assertThat(visitor.nextBooking()).isNull();
        verify(bookings).findNearestApprovedBookings(List.of(3L), NOW);
    }

    @Test
    void requiresCompletedApprovedRentalBeforePublishingComment() {
        when(users.findById(2L)).thenReturn(Optional.of(renter));
        when(items.findById(3L)).thenReturn(Optional.of(saw));
        var text = new CommentRequestDto("Nice");
        assertThatThrownBy(() -> service.addComment(2, 3, text)).isInstanceOf(ValidationException.class);
        verifyNoInteractions(comments);
        when(bookings.existsByItemIdAndBookerIdAndStatusAndEndLessThanEqual(3, 2, BookingStatus.APPROVED, NOW))
                .thenReturn(true);
        when(comments.save(any())).thenAnswer(call -> call.getArgument(0));
        var result = service.addComment(2, 3, text);
        assertThat(result.text()).isEqualTo("Nice");
        assertThat(result.created()).isEqualTo(NOW);
        assertThat(result.authorName()).isEqualTo("Renter");
    }
}
