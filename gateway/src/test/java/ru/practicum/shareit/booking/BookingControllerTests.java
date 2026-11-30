package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.autoconfigure.validation.ValidationConfigurationCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.dto.BookingRequestDto;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
@Import(BookingControllerTests.ValidationClock.class)
class BookingControllerTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-04-10T12:00:00Z"), ZoneOffset.UTC);

    @TestConfiguration
    static class ValidationClock {
        @Bean
        ValidationConfigurationCustomizer fixedClockProvider() {
            return configuration -> configuration.clockProvider(() -> CLOCK);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private BookingClient client;

    @Test
    void createForwardsRequestAndResponse() throws Exception {
        LocalDateTime start = LocalDateTime.now(CLOCK).plusDays(1).withNano(0);
        LocalDateTime end = start.plusHours(1);
        BookingRequestDto request = new BookingRequestDto(42L, start, end);
        when(client.create(7L, request)).thenReturn(ResponseEntity.status(201).body(Map.of("id", 42)));

        mvc.perform(post("/bookings")
                        .header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":42,\"start\":\"%s\",\"end\":\"%s\"}".formatted(start, end)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
        verify(client).create(7L, request);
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
        when(client.getAllByBooker(7L, "ALL", 0, 10))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/bookings")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void getAllByOwnerForwardsRequestAndResponse() throws Exception {
        when(client.getAllByOwner(7L, "WAITING", 3, 2))
                .thenReturn(ResponseEntity.ok(List.of(Map.of("id", 42))));

        mvc.perform(get("/bookings/owner?state=WAITING&from=3&size=2")
                        .header("X-Sharer-User-Id", 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(42));
    }

    @Test
    void missingUserHeaderPreservesErrorContract() throws Exception {
        mvc.perform(get("/bookings"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Missing required header X-Sharer-User-Id"));

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @CsvSource({"42,-1,2", "42,0,2", "42,2,1", "42,2,2", "42,,2", "42,2,", "42,,", ",2,3", "0,2,3", "-1,2,3"})
    void rejectsInvalidBookingWithoutCallingClient(Long itemId, Integer startDays, Integer endDays) throws Exception {
        LocalDateTime now = LocalDateTime.now(CLOCK).withNano(0);
        String body = "{\"itemId\":%s,\"start\":%s,\"end\":%s}".formatted(
                itemId, startDays == null ? "null" : "\"" + now.plusDays(startDays) + "\"",
                endDays == null ? "null" : "\"" + now.plusDays(endDays) + "\"");

        mvc.perform(post("/bookings").header("X-Sharer-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @CsvSource({"/bookings,INVALID", "/bookings/owner,INVALID", "/bookings,waiting"})
    void rejectsUnknownAndLowerCaseStateWithoutCallingClient(String path, String state) throws Exception {
        mvc.perform(get(path).param("state", state).header("X-Sharer-User-Id", 7))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid format for state"));

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @CsvSource({"/bookings,from,-1", "/bookings/owner,size,0", "/bookings,size,abc"})
    void rejectsInvalidPaginationWithoutCallingClient(String path, String parameter, String value) throws Exception {
        mvc.perform(get(path).param(parameter, value).header("X-Sharer-User-Id", 7))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/bookings/42", "/bookings/42?approved=abc", "/bookings/abc?approved=true"})
    void rejectsInvalidApprovalWithoutCallingClient(String path) throws Exception {
        mvc.perform(patch(path).header("X-Sharer-User-Id", 7))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());

        verifyNoInteractions(client);
    }
}
