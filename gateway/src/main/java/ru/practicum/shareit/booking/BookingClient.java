package ru.practicum.shareit.booking;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import ru.practicum.shareit.booking.dto.BookingRequestDto;
import ru.practicum.shareit.client.BaseClient;

import java.util.Map;

@Component
public class BookingClient extends BaseClient {
    public BookingClient(RestTemplate rest) {
        super(rest);
    }

    public ResponseEntity<Object> create(long bookerId, BookingRequestDto dto) {
        return post("/bookings", bookerId, dto);
    }

    public ResponseEntity<Object> approve(long ownerId, long bookingId, boolean approved) {
        return patch("/bookings/" + bookingId + "?approved={approved}", ownerId, Map.of("approved", approved), null);
    }

    public ResponseEntity<Object> getById(long userId, long bookingId) {
        return get("/bookings/" + bookingId, userId);
    }

    public ResponseEntity<Object> getAllByBooker(long bookerId, String state) {
        return get("/bookings?state={state}", bookerId, Map.of("state", state));
    }

    public ResponseEntity<Object> getAllByOwner(long ownerId, String state) {
        return get("/bookings/owner?state={state}", ownerId, Map.of("state", state));
    }
}
