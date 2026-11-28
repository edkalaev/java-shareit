package ru.practicum.shareit.request;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.exception.ValidationException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItemRequestServiceTests {
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 10, 12, 0);
    private static final ValidatorFactory VALIDATION = Validation.buildDefaultValidatorFactory();

    @Mock
    private ItemRequestRepository requests;
    @Mock
    private ItemRepository items;
    @Mock
    private UserRepository users;

    private final User author = new User(1L, "Author", "author@unit.example");
    private final User responder = new User(2L, "Responder", "responder@unit.example");
    private ItemRequestService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new ItemRequestServiceImpl(requests, users, items, VALIDATION.getValidator(), clock);
    }

    @AfterAll
    static void closeValidatorFactory() {
        VALIDATION.close();
    }

    @Test
    void createsRequestWithServerTimeAndHeaderUser() {
        when(users.findForUpdate(1L)).thenReturn(Optional.of(author));
        when(requests.save(any(ItemRequest.class))).thenAnswer(invocation -> {
            ItemRequest request = invocation.getArgument(0);
            assertThat(request.getId()).isNull();
            assertThat(request.getRequestor()).isSameAs(author);
            assertThat(request.getCreated()).isEqualTo(NOW);
            request.setId(3L);
            return request;
        });

        assertThat(service.create(1L, new ItemRequestCreateDto("Need a drill")))
                .isEqualTo(new ItemRequestDto(3L, "Need a drill", NOW, List.of()));
        verifyNoInteractions(items);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t\n", "\u2003"})
    void rejectsBlankDescriptions(String description) {
        when(users.findForUpdate(1L)).thenReturn(Optional.of(author));

        assertThatThrownBy(() -> service.create(1L, new ItemRequestCreateDto(description)))
                .isInstanceOf(ValidationException.class).hasMessage("description must not be blank");
        verifyNoInteractions(requests, items);
    }

    @Test
    void rejectsAnUnknownAuthorOrViewer() {
        assertThatThrownBy(() -> service.create(9L, new ItemRequestCreateDto("Need a drill")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getOwn(9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getOthers(9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getById(9L, 3L)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(requests, items);
    }

    @Test
    void groupsMultipleAnswersForOwnRequestsAndKeepsEmptyLists() {
        ItemRequest newest = new ItemRequest(3L, "Need a drill", author, NOW);
        ItemRequest oldest = new ItemRequest(2L, "Need a ladder", author, NOW.minusDays(1));
        when(users.existsById(1L)).thenReturn(true);
        when(requests.findAllByRequestorIdOrderByCreatedDescIdDesc(1L)).thenReturn(List.of(newest, oldest));
        when(items.findAllByRequestIdInOrderById(List.of(3L, 2L))).thenReturn(List.of(
                new Item(4L, "Drill", "Cordless", false, responder, newest),
                new Item(5L, "Hammer drill", "With bits", true, author, newest)));

        assertThat(service.getOwn(1L)).containsExactly(
                new ItemRequestDto(3L, "Need a drill", NOW,
                        List.of(new ItemAnswerDto(4L, "Drill", 2L), new ItemAnswerDto(5L, "Hammer drill", 1L))),
                new ItemRequestDto(2L, "Need a ladder", NOW.minusDays(1), List.of()));
    }

    @Test
    void fetchesOnlyOtherUsersRequestsAndBatchesTheirAnswers() {
        ItemRequest request = new ItemRequest(3L, "Need a drill", author, NOW);
        when(users.existsById(2L)).thenReturn(true);
        when(requests.findAllByRequestorIdNotOrderByCreatedDescIdDesc(2L)).thenReturn(List.of(request));
        when(items.findAllByRequestIdInOrderById(List.of(3L))).thenReturn(
                List.of(new Item(4L, "Drill", "Cordless", true, responder, request)));

        assertThat(service.getOthers(2L)).containsExactly(
                new ItemRequestDto(3L, "Need a drill", NOW, List.of(new ItemAnswerDto(4L, "Drill", 2L))));
    }

    @Test
    void skipsAnswerQueryForEmptyRequestList() {
        when(users.existsById(1L)).thenReturn(true);

        assertThat(service.getOwn(1L)).isEmpty();
        assertThat(service.getOthers(1L)).isEmpty();
        verifyNoInteractions(items);
    }

    @Test
    void letsAnotherUserViewRequestAndReportsMissingRequest() {
        ItemRequest request = new ItemRequest(3L, "Need a drill", author, NOW);
        when(users.existsById(2L)).thenReturn(true);
        when(requests.findById(3L)).thenReturn(Optional.of(request));

        assertThat(service.getById(2L, 3L)).isEqualTo(new ItemRequestDto(3L, "Need a drill", NOW, List.of()));
        assertThatThrownBy(() -> service.getById(2L, 9L)).isInstanceOf(NotFoundException.class)
                .hasMessage("Item request not found");
    }
}
