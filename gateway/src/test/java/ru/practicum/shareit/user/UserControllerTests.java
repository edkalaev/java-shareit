package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
class UserControllerTests {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserClient client;

    @Test
    void createForwardsRequestAndResponse() throws Exception {
        when(client.create(new UserDto(null, "Ann", "a@b.c")))
                .thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ann\",\"email\":\"a@b.c\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void updateForwardsRequestAndResponse() throws Exception {
        when(client.update(42L, new UserDto(null, "Ed", null)))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(patch("/users/42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getByIdForwardsRequestAndResponse() throws Exception {
        when(client.getById(42L))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(get("/users/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getAllForwardsRequestAndResponse() throws Exception {
        when(client.getAll())
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void deleteForwardsRequestAndResponse() throws Exception {
        when(client.delete(42L))
                .thenReturn(ResponseEntity.ok().build());

        mvc.perform(delete("/users/42"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
        verify(client).delete(42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"name\":\"Ann\",\"email\":\"not-an-email\"}",
            "{\"name\":\"Ann\",\"email\":\"\"}",
            "{\"name\":\"  \",\"email\":\"a@b.c\"}",
            "{\"name\":\"\u2003\",\"email\":\"a@b.c\"}",
            "{\"email\":\"a@b.c\"}",
            "{\"name\":\"Ann\"}",
            "{"
    })
    void rejectsInvalidCreationWithoutCallingClient(String body) throws Exception {
        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":\"  \"}", "{\"name\":\" \",\"email\":\"new@example.com\"}",
            "{\"email\":\"invalid\"}", "{\"email\":\"\"}"})
    void rejectsInvalidPatchWithoutCallingClient(String body) throws Exception {
        mvc.perform(patch("/users/42").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @Test
    void preservesUpstreamHttpErrorBodyAndStatus() throws Exception {
        String body = "{\"error\":\"Email is already in use\"}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        when(client.getById(42L)).thenThrow(HttpClientErrorException.create(
                HttpStatus.CONFLICT, "Conflict", headers, body.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8));

        mvc.perform(get("/users/42"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().string(body));
    }

    @Test
    void mapsUnexpectedRestClientFailureToBadGateway() throws Exception {
        when(client.getAll()).thenThrow(new RestClientException("Invalid upstream response"));

        mvc.perform(get("/users"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").isString());
    }
}
