package ru.practicum.shareit.request;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.dto.ItemWithBookingsDto;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class ItemRequestJsonTests {
    private static final LocalDateTime CREATED = LocalDateTime.of(2027, 1, 10, 12, 0);

    @Autowired
    private JacksonTester<ItemRequestCreateDto> createJson;

    @Autowired
    private JacksonTester<ItemRequestDto> requestJson;

    @Autowired
    private JacksonTester<ItemDto> itemJson;

    @Autowired
    private JacksonTester<ItemWithBookingsDto> detailsJson;

    @Test
    void readsRequestDescription() throws Exception {
        assertThat(createJson.parseObject("{\"description\":\"Need a drill\"}"))
                .isEqualTo(new ItemRequestCreateDto("Need a drill"));
    }

    @Test
    void writesCreatedAndAnswerFields() throws Exception {
        var json = requestJson.write(new ItemRequestDto(3L, "Need a drill", CREATED,
                List.of(new ItemAnswerDto(5L, "Drill", 2L))));
        assertThat(json).isEqualToJson("{\"id\":3,\"description\":\"Need a drill\","
                + "\"created\":\"2027-01-10T12:00:00\",\"items\":[{\"id\":5,\"name\":\"Drill\",\"ownerId\":2}]}");
        assertThat(requestJson.write(new ItemRequestDto(3L, "Need a drill", CREATED, List.of())))
                .hasEmptyJsonPathValue("$.items");
    }

    @Test
    void readsAndWritesOptionalItemRequestId() throws Exception {
        assertThat(itemJson.parseObject("{\"requestId\":3}").getRequestId()).isEqualTo(3L);
        assertThat(itemJson.parseObject("{}").getRequestId()).isNull();
        assertThat(itemJson.write(new ItemDto(5L, "Drill", "Cordless", true, 3L)))
                .extractingJsonPathNumberValue("$.requestId").isEqualTo(3);
        assertThat(itemJson.write(new ItemDto(5L, "Drill", "Cordless", true, null)))
                .doesNotHaveJsonPath("$.requestId");
        assertThat(detailsJson.write(new ItemWithBookingsDto(5L, "Drill", "Cordless", true,
                null, null, List.of(), 3L))).extractingJsonPathNumberValue("$.requestId").isEqualTo(3);
        assertThat(detailsJson.write(new ItemWithBookingsDto(5L, "Drill", "Cordless", true,
                null, null, List.of(), null))).doesNotHaveJsonPath("$.requestId");
    }
}
