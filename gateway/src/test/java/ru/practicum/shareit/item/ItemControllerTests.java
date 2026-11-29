package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.item.dto.CommentRequestDto;
import ru.practicum.shareit.item.dto.ItemDto;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ItemController.class)
class ItemControllerTests {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ItemClient client;

    @Test
    void createForwardsRequestAndResponse() throws Exception {
        when(client.create(7L, new ItemDto(null, "Saw", "Small", true, 9L)))
                .thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/items")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Saw\",\"description\":\"Small\",\"available\":true,\"requestId\":9}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void updateForwardsRequestAndResponse() throws Exception {
        when(client.update(7L, 42L, new ItemDto(null, "Saw", null, null, null)))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(patch("/items/42")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Saw\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getByIdForwardsRequestAndResponse() throws Exception {
        when(client.getById(42L, null))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(get("/items/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getByIdWithViewerForwardsRequestAndResponse() throws Exception {
        when(client.getById(42L, 7L))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(get("/items/42")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getAllByOwnerForwardsRequestAndResponse() throws Exception {
        when(client.getAllByOwner(7L))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/items")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void addCommentForwardsRequestAndResponse() throws Exception {
        when(client.addComment(7L, 42L, new CommentRequestDto("Nice")))
                .thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/items/42/comment")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Nice\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void searchForwardsRequestAndResponse() throws Exception {
        when(client.search("дрель +&%"))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/items/search")
                        .param("text", "дрель +&%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }
}
