package ru.practicum.shareit.booking.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record BookingRequestDto(@NotNull @Positive Long itemId, @NotNull @Future LocalDateTime start,
                                @NotNull LocalDateTime end) {
    @JsonIgnore
    @AssertTrue(message = "end must be after start")
    public boolean isEndAfterStart() {
        return start == null || end == null || end.isAfter(start);
    }
}
