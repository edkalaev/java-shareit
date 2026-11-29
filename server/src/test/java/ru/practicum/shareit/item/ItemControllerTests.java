package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.CommentRequestDto;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.dto.ItemWithBookingsDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ItemController.class)
class ItemControllerTests {
    private static final String HEADER = "X-Sharer-User-Id";
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ItemService items;

    @Test
    void changesAvailabilityWithoutSupplyingName() throws Exception {
        when(items.update(eq(2L), eq(5L), argThat(dto -> dto.getName() == null && Boolean.FALSE.equals(dto.getAvailable()))))
                .thenReturn(new ItemDto(5L, "Saw", "Tool", false, null));
        mvc.perform(patch("/items/5").header(HEADER, 2).contentType(APPLICATION_JSON).content("{\"available\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void readsDetailsAndListsOwnedItems() throws Exception {
        var details = new ItemWithBookingsDto(5L, "Saw", "Tool", true, null, null, List.of(), 3L);
        when(items.getById(5L, null)).thenReturn(details);
        when(items.getAllByOwner(2L)).thenReturn(List.of(details));
        mvc.perform(get("/items/5")).andExpect(status().isOk()).andExpect(jsonPath("$.comments").isArray());
        mvc.perform(get("/items").header(HEADER, 2)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requestId").value(3));
    }

    @Test
    void searchesUsingTextParameter() throws Exception {
        when(items.search("дрель +")).thenReturn(List.of(new ItemDto(5L, "Дрель +", "Tool", true, null)));
        mvc.perform(get("/items/search").param("text", "дрель +")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5));
    }

    @Test
    void publishesCommentWithAuthorFromHeader() throws Exception {
        when(items.addComment(2, 5, new CommentRequestDto("Works"))).thenReturn(
                new CommentDto(8L, "Works", "Ann", LocalDateTime.of(2027, 1, 1, 12, 0)));
        mvc.perform(post("/items/5/comment").header(HEADER, 2).contentType(APPLICATION_JSON)
                        .content("{\"text\":\"Works\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.authorName").value("Ann"));
    }
}
