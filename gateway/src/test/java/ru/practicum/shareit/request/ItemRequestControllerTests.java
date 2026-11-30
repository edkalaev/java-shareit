package ru.practicum.shareit.request;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ItemRequestController.class)
class ItemRequestControllerTests {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ItemRequestClient client;

    @Test
    void createForwardsRequestAndResponse() throws Exception {
        when(client.create(7L, new ItemRequestCreateDto("Need saw")))
                .thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/requests")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Need saw\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getOwnForwardsRequestAndResponse() throws Exception {
        when(client.getOwn(7L))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/requests")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void getOthersForwardsRequestAndResponse() throws Exception {
        when(client.getOthers(7L))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/requests/all")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void getByIdForwardsRequestAndResponse() throws Exception {
        when(client.getById(7L, 42L))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(get("/requests/42")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"description\":null}", "{\"description\":\"\"}", "{\"description\":\"   \"}",
            "{\"description\":\"\\t\\n\"}", "{\"description\":\"\u2003\"}"})
    void rejectsBlankDescriptionWithoutCallingClient(String body) throws Exception {
        mvc.perform(post("/requests").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(startsWith("description ")));

        verifyNoInteractions(client);
    }

    @Test
    void rejectsInvalidUserHeaderWithoutCallingClient() throws Exception {
        mvc.perform(get("/requests").header("X-Sharer-User-Id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }
}
