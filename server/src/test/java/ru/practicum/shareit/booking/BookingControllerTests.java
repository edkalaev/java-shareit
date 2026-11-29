package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequestDto;
import ru.practicum.shareit.exception.ForbiddenException;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
class BookingControllerTests {
    private static final String HEADER = "X-Sharer-User-Id";
    private static final LocalDateTime START = LocalDateTime.of(2027, 4, 10, 12, 0);
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private BookingService bookings;
    private final BookingDto waiting = new BookingDto(7L, START, START.plusHours(1),
            new BookingDto.ItemSummary(3L, "Saw"), new BookingDto.BookerSummary(2L), BookingStatus.WAITING);

    @Test
    void createsAndReadsBooking() throws Exception {
        when(bookings.create(2, new BookingRequestDto(3L, START, START.plusHours(1)))).thenReturn(waiting);
        when(bookings.getById(2, 7)).thenReturn(waiting);
        mvc.perform(post("/bookings").header(HEADER, 2).contentType(APPLICATION_JSON)
                        .content("{\"itemId\":3,\"start\":\"2027-04-10T12:00\",\"end\":\"2027-04-10T13:00\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("WAITING"));
        mvc.perform(get("/bookings/7").header(HEADER, 2)).andExpect(status().isOk())
                .andExpect(jsonPath("$.booker.id").value(2));
    }

    @Test
    void forwardsDecisionAndReturnsForbiddenForNonOwner() throws Exception {
        when(bookings.approve(1, 7, false)).thenReturn(new BookingDto(7L, START, waiting.end(),
                waiting.item(), waiting.booker(), BookingStatus.REJECTED));
        when(bookings.approve(2, 7, true)).thenThrow(new ForbiddenException("Only the owner may approve"));
        mvc.perform(patch("/bookings/7?approved=false").header(HEADER, 1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(patch("/bookings/7?approved=true").header(HEADER, 2)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only the owner may approve"));
    }

    @Test
    void routesFilteredPagesByRole() throws Exception {
        when(bookings.getAllByBooker(2, BookingState.ALL, 0, 10)).thenReturn(List.of(waiting));
        when(bookings.getAllByOwner(1, BookingState.WAITING, 3, 2)).thenReturn(List.of(waiting));
        mvc.perform(get("/bookings").header(HEADER, 2)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7));
        mvc.perform(get("/bookings/owner?state=WAITING&from=3&size=2").header(HEADER, 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].item.name").value("Saw"));
    }
}
