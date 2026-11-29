package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import ru.practicum.shareit.item.dto.ItemDto;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class ItemPatchJsonTests {
    @Autowired
    private JacksonTester<ItemDto> items;

    @Test
    void forwardsExplicitFalseAndOmitsAbsentPatchFields() throws Exception {
        var patch = items.parseObject("{\"available\":false}");
        assertThat(patch).isEqualTo(new ItemDto(null, null, null, false, null));
        assertThat(items.write(patch)).isStrictlyEqualToJson("{\"available\":false}");
    }
}
