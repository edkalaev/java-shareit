package ru.practicum.shareit.user;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.groups.Default;
import ru.practicum.shareit.validation.OnUpdate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserDto(
        Long id,
        @NotBlank @Pattern(regexp = OnUpdate.NON_BLANK, groups = {Default.class, OnUpdate.class},
                message = "must not be blank") String name,
        @NotBlank @Pattern(regexp = OnUpdate.NON_BLANK, groups = OnUpdate.class, message = "must not be blank")
        @Email(groups = {Default.class, OnUpdate.class}) String email) {
}
