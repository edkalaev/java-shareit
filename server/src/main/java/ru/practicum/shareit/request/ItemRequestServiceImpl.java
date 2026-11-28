package ru.practicum.shareit.request;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.exception.ValidationException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemRequestServiceImpl implements ItemRequestService {
    private final ItemRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;
    private final Validator validator;
    private final Clock clock;

    @Override
    @Transactional
    public ItemRequestDto create(long userId, ItemRequestCreateDto dto) {
        User requestor = userRepository.findForUpdate(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (!validator.validate(dto).isEmpty()) {
            throw new ValidationException("description must not be blank");
        }
        ItemRequest request = ItemRequestMapper.toModel(dto, requestor, LocalDateTime.now(clock));
        return ItemRequestMapper.toDto(requestRepository.save(request), List.of());
    }

    @Override
    public List<ItemRequestDto> getOwn(long userId) {
        requireUser(userId);
        return withAnswers(requestRepository.findAllByRequestorIdOrderByCreatedDescIdDesc(userId));
    }

    @Override
    public List<ItemRequestDto> getOthers(long userId) {
        requireUser(userId);
        return withAnswers(requestRepository.findAllByRequestorIdNotOrderByCreatedDescIdDesc(userId));
    }

    @Override
    public ItemRequestDto getById(long userId, long requestId) {
        requireUser(userId);
        ItemRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Item request not found"));
        return withAnswers(List.of(request)).getFirst();
    }

    private void requireUser(long userId) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("User not found");
        }
    }

    private List<ItemRequestDto> withAnswers(List<ItemRequest> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }

        List<Long> requestIds = requests.stream().map(ItemRequest::getId).toList();
        Map<Long, List<ItemAnswerDto>> answers = new HashMap<>();
        for (Item item : itemRepository.findAllByRequestIdInOrderById(requestIds)) {
            answers.computeIfAbsent(item.getRequest().getId(), id -> new ArrayList<>())
                    .add(ItemRequestMapper.toAnswer(item));
        }

        return requests.stream()
                .map(request -> ItemRequestMapper.toDto(request, answers.getOrDefault(request.getId(), List.of())))
                .toList();
    }
}
