package ru.practicum.shareit.request;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.ItemController;
import ru.practicum.shareit.item.ItemService;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ItemRequestController.class, ItemController.class})
class ItemRequestControllerTests {
    private static final String USER_HEADER = "X-Sharer-User-Id";
    private static final LocalDateTime CREATED = LocalDateTime.of(2027, 1, 10, 12, 0);
    private static final ItemRequestDto WITH_ANSWER = new ItemRequestDto(3L, "Need a drill", CREATED,
            List.of(new ItemAnswerDto(5L, "Drill", 2L)));

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ItemRequestService requestService;

    @MockBean
    private ItemService itemService;

    @Test
    void acceptsOnlyDescriptionFromCreateBody() throws Exception {
        when(requestService.create(1L, new ItemRequestCreateDto("Need a drill")))
                .thenReturn(new ItemRequestDto(3L, "Need a drill", CREATED, List.of()));

        mvc.perform(post("/requests").header(USER_HEADER, 1L).contentType(APPLICATION_JSON)
                        .content("{\"description\":\"Need a drill\",\"id\":9,\"requestor\":{\"id\":8},"
                                + "\"created\":\"2020-01-01T12:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.description").value("Need a drill"))
                .andExpect(jsonPath("$.created").value("2027-01-10T12:00:00"))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void delegatesOwnAndOtherListsToDifferentServiceMethods() throws Exception {
        when(requestService.getOwn(1L)).thenReturn(List.of());
        when(requestService.getOthers(1L)).thenReturn(List.of(WITH_ANSWER));

        mvc.perform(get("/requests").header(USER_HEADER, 1L))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/requests/all").header(USER_HEADER, 1L))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].items[0].ownerId").value(2));
    }

    @Test
    void returnsRequestDetailsOrNotFound() throws Exception {
        when(requestService.getById(2L, 3L)).thenReturn(WITH_ANSWER);
        when(requestService.getById(2L, 9L)).thenThrow(new NotFoundException("Item request not found"));

        mvc.perform(get("/requests/{id}", 3L).header(USER_HEADER, 2L))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].name").value("Drill"));
        mvc.perform(get("/requests/{id}", 9L).header(USER_HEADER, 2L))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("Item request not found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/requests", "/requests/all", "/requests/3"})
    void requiresUserHeaderForReadEndpoints(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isBadRequest());
        verifyNoInteractions(requestService);
    }

    @Test
    void requiresUserHeaderForCreate() throws Exception {
        mvc.perform(post("/requests").contentType(APPLICATION_JSON).content("{\"description\":\"Need a drill\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(requestService);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void passesOptionalRequestIdToItemService(boolean linked) throws Exception {
        Long requestId = linked ? 3L : null;
        when(itemService.create(eq(2L), any(ItemDto.class))).thenAnswer(invocation -> {
            ItemDto dto = invocation.getArgument(1);
            assertThat(dto.getRequestId()).isEqualTo(requestId);
            return new ItemDto(5L, dto.getName(), dto.getDescription(), dto.getAvailable(), requestId);
        });

        String body = linked
                ? "{\"name\":\"Drill\",\"description\":\"Cordless\",\"available\":true,\"requestId\":3}"
                : "{\"name\":\"Drill\",\"description\":\"Cordless\",\"available\":true}";
        var result = mvc.perform(post("/items").header(USER_HEADER, 2L).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(5));
        if (linked) {
            result.andExpect(jsonPath("$.requestId").value(3));
        } else {
            result.andExpect(jsonPath("$.requestId").doesNotHaveJsonPath());
        }
    }
}
