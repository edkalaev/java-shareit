package ru.practicum.shareit.item.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import ru.practicum.shareit.booking.dto.BookingShortDto;

import java.util.List;

public record ItemWithBookingsDto(Long id, String name, String description, Boolean available,
                                  BookingShortDto lastBooking, BookingShortDto nextBooking, List<CommentDto> comments,
                                  @JsonInclude(JsonInclude.Include.NON_NULL) Long requestId) {
}
