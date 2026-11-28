package ru.practicum.shareit.request;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;

import java.time.LocalDateTime;
import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ItemRequestMapper {
    public static ItemRequest toModel(ItemRequestCreateDto dto, User requestor, LocalDateTime created) {
        return new ItemRequest(null, dto.description(), requestor, created);
    }

    public static ItemRequestDto toDto(ItemRequest request, List<ItemAnswerDto> items) {
        return new ItemRequestDto(request.getId(), request.getDescription(), request.getCreated(), items);
    }

    public static ItemAnswerDto toAnswer(Item item) {
        return new ItemAnswerDto(item.getId(), item.getName(), item.getOwner().getId());
    }
}
