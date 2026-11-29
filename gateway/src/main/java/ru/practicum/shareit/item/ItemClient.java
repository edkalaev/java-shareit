package ru.practicum.shareit.item;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import ru.practicum.shareit.client.BaseClient;
import ru.practicum.shareit.item.dto.CommentRequestDto;
import ru.practicum.shareit.item.dto.ItemDto;

import java.util.Map;

@Component
public class ItemClient extends BaseClient {
    public ItemClient(RestTemplate rest) {
        super(rest);
    }

    public ResponseEntity<Object> create(long ownerId, ItemDto dto) {
        return post("/items", ownerId, dto);
    }

    public ResponseEntity<Object> update(long ownerId, long itemId, ItemDto dto) {
        return patch("/items/" + itemId, ownerId, dto);
    }

    public ResponseEntity<Object> getById(long itemId, Long viewerId) {
        return get("/items/" + itemId, viewerId, null);
    }

    public ResponseEntity<Object> getAllByOwner(long ownerId) {
        return get("/items", ownerId);
    }

    public ResponseEntity<Object> addComment(long authorId, long itemId, CommentRequestDto dto) {
        return post("/items/" + itemId + "/comment", authorId, dto);
    }

    public ResponseEntity<Object> search(String text) {
        return get("/items/search?text={text}", null, Map.of("text", text));
    }
}
