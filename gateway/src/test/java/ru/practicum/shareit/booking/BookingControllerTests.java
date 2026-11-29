package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.dto.BookingRequestDto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
class BookingControllerTests {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private BookingClient client;

    @Test
    void createForwardsRequestAndResponse() throws Exception {
        when(client.create(7L, new BookingRequestDto(42L,
                LocalDateTime.parse("2026-12-01T10:00"),
                LocalDateTime.parse("2026-12-01T11:00"))))
                .thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/bookings")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":42,\"start\":\"2026-12-01T10:00:00\",\"end\":\"2026-12-01T11:00:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void approveForwardsRequestAndResponse() throws Exception {
        when(client.approve(7L, 42L, false))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(patch("/bookings/42?approved=false")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getByIdForwardsRequestAndResponse() throws Exception {
        when(client.getById(7L, 42L))
                .thenReturn(ResponseEntity.ok(Map.of("id", 42)));

        mvc.perform(get("/bookings/42")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    void getAllByBookerForwardsRequestAndResponse() throws Exception {
        when(client.getAllByBooker(7L, "ALL"))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/bookings")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void getAllByOwnerForwardsRequestAndResponse() throws Exception {
        when(client.getAllByOwner(7L, "WAITING"))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/bookings/owner?state=WAITING")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void missingUserHeaderPreservesErrorContract() throws Exception {
        mvc.perform(get("/bookings"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Missing required header X-Sharer-User-Id"));
    }
}
