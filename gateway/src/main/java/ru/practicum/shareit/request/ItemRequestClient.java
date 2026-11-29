package ru.practicum.shareit.request;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import ru.practicum.shareit.client.BaseClient;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;

@Component
public class ItemRequestClient extends BaseClient {
    public ItemRequestClient(RestTemplate rest) {
        super(rest);
    }

    public ResponseEntity<Object> create(long userId, ItemRequestCreateDto dto) {
        return post("/requests", userId, dto);
    }

    public ResponseEntity<Object> getOwn(long userId) {
        return get("/requests", userId);
    }

    public ResponseEntity<Object> getOthers(long userId) {
        return get("/requests/all", userId);
    }

    public ResponseEntity<Object> getById(long userId, long requestId) {
        return get("/requests/" + requestId, userId);
    }
}
