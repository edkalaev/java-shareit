package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"name\":\" \",\"description\":\"Small\",\"available\":true}",
            "{\"description\":\"Small\",\"available\":false}",
            "{\"name\":\"Saw\",\"available\":false}",
            "{\"name\":\"Saw\",\"description\":\"Small\"}",
            "{\"name\":\"Saw\",\"description\":\"\",\"available\":true}",
            "{\"name\":\"Saw\",\"description\":\"\u2003\",\"available\":true}",
            "{\"name\":\"Saw\",\"description\":\"   \",\"available\":true}"
    })
    void rejectsInvalidCreationWithoutCallingClient(String body) throws Exception {
        mvc.perform(post("/items").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @Test
    void acceptsFalseWithoutRequestIdOnCreateAndOnPatch() throws Exception {
        ItemDto newItem = new ItemDto(null, "Saw", "Small", false, null);
        ItemDto changes = new ItemDto(null, null, null, false, null);
        when(client.create(7L, newItem)).thenReturn(ResponseEntity.ok().build());
        when(client.update(7L, 42L, changes)).thenReturn(ResponseEntity.ok().build());

        mvc.perform(post("/items").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Saw\",\"description\":\"Small\",\"available\":false}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/items/42").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}"))
                .andExpect(status().isOk());

        verify(client).create(7L, newItem);
        verify(client).update(7L, 42L, changes);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":\"\"}", "{\"description\":\"   \"}"})
    void rejectsBlankPatchWithoutCallingClient(String body) throws Exception {
        mvc.perform(patch("/items/42").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"text\":\"\"}", "{\"text\":\"   \"}", "{\"text\":\"\u2003\"}"})
    void rejectsBlankCommentWithoutCallingClient(String body) throws Exception {
        mvc.perform(post("/items/42/comment").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(startsWith("text ")));

        verifyNoInteractions(client);
    }
}
