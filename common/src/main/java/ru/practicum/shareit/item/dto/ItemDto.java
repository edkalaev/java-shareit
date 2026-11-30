package ru.practicum.shareit.item.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.groups.Default;
import ru.practicum.shareit.validation.OnUpdate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ItemDto(
        Long id,
        @NotBlank @Pattern(regexp = OnUpdate.NON_BLANK, groups = {Default.class, OnUpdate.class},
                message = "must not be blank") String name,
        @NotBlank @Pattern(regexp = OnUpdate.NON_BLANK, groups = {Default.class, OnUpdate.class},
                message = "must not be blank") String description,
        @NotNull Boolean available,
        Long requestId) {
}
