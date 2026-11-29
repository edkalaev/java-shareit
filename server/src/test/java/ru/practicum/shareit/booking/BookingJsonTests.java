package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequestDto;
import ru.practicum.shareit.booking.dto.BookingShortDto;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.ItemWithBookingsDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class BookingJsonTests {
    private static final LocalDateTime START = LocalDateTime.of(2027, 1, 10, 12, 0);
    @Autowired
    private JacksonTester<BookingRequestDto> requests;
    @Autowired
    private JacksonTester<BookingDto> bookings;
    @Autowired
    private JacksonTester<ItemWithBookingsDto> details;

    @Test
    void readsLocalDatesAndWritesStatusAndCompactParticipants() throws Exception {
        var request = requests.parseObject("{\"itemId\":3,\"start\":\"2027-01-10T12:00:00\",\"end\":\"2027-01-10T13:00:00\"}");
        assertThat(request).isEqualTo(new BookingRequestDto(3L, START, START.plusHours(1)));
        BookingDto booking = new BookingDto(7L, request.start(), request.end(),
                new BookingDto.ItemSummary(3L, "Saw"), new BookingDto.BookerSummary(2L), BookingStatus.APPROVED);
        assertThat(bookings.write(booking)).isStrictlyEqualToJson("{\"id\":7,\"start\":\"2027-01-10T12:00:00\",\"end\":\"2027-01-10T13:00:00\",\"status\":\"APPROVED\","
                + "\"item\":{\"id\":3,\"name\":\"Saw\"},\"booker\":{\"id\":2}}");
    }

    @Test
    void writesOwnerBookingSummariesAndCommentAuthorAndTimestamp() throws Exception {
        var last = new BookingShortDto(7L, 2L, START.minusHours(2), START);
        var next = new BookingShortDto(8L, 4L, START.plusHours(1), START.plusHours(2));
        var comment = new CommentDto(9L, "Nice", "Ann", START);
        var json = details.write(new ItemWithBookingsDto(3L, "Saw", "Tool", false, last, next,
                List.of(comment), null));
        assertThat(json).extractingJsonPathBooleanValue("$.available").isFalse();
        assertThat(json).extractingJsonPathNumberValue("$.lastBooking.bookerId").isEqualTo(2);
        assertThat(json).extractingJsonPathNumberValue("$.nextBooking.id").isEqualTo(8);
        assertThat(json).extractingJsonPathStringValue("$.comments[0].authorName").isEqualTo("Ann");
        assertThat(json).extractingJsonPathStringValue("$.comments[0].created").isEqualTo("2027-01-10T12:00:00");
    }
}
