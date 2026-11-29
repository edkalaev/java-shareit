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

    public ResponseEntity<Object> getAllByBooker(long bookerId, String state, int from, int size) {
        return get("/bookings?state={state}&from={from}&size={size}", bookerId,
                Map.of("state", state, "from", from, "size", size));
    }

    public ResponseEntity<Object> getAllByOwner(long ownerId, String state, int from, int size) {
        return get("/bookings/owner?state={state}&from={from}&size={size}", ownerId,
                Map.of("state", state, "from", from, "size", size));
    }
}
