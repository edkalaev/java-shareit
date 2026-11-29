package ru.practicum.shareit.item;

import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.H2TestDatabase;
import ru.practicum.shareit.booking.Booking;
import ru.practicum.shareit.booking.BookingService;
import ru.practicum.shareit.booking.BookingState;
import ru.practicum.shareit.booking.BookingStatus;
import ru.practicum.shareit.item.model.Comment;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.ItemRequest;
import ru.practicum.shareit.request.ItemRequestService;
import ru.practicum.shareit.user.User;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@H2TestDatabase
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional
class ItemListQueryIntegrationTests {
    @Autowired
    private EntityManager entities;
    @Autowired
    private ItemService items;
    @Autowired
    private BookingService bookings;
    @Autowired
    private ItemRequestService requests;

    @Test
    void mapsListsWithoutFetchingEachItemsOwnerBookerAuthorOrRequestSeparately() {
        LocalDateTime start = LocalDateTime.of(2025, 1, 1, 12, 0);
        var owner = new User(null, "Owner", "owner@lists.example");
        entities.persist(owner);
        for (int index = 1; index <= 5; index++) {
            var renter = new User(null, "Renter " + index, index + "@lists.example");
            entities.persist(renter);
            var request = new ItemRequest(null, "Need a drill", renter, start);
            entities.persist(request);
            var item = new Item(null, "Drill " + index, "Tool", true, owner, request);
            entities.persist(item);
            entities.persist(new Booking(null, start, start.plusHours(1), item, renter, BookingStatus.APPROVED));
            entities.persist(new Comment(null, "Good", item, renter, start.plusDays(1)));
        }
        entities.flush();
        entities.clear();
        var statistics = entities.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        assertThat(items.getAllByOwner(owner.getId())).hasSize(5).allSatisfy(dto ->
                assertThat(dto.comments().getFirst().authorName()).startsWith("Renter"));
        // Check user, load items, fetch comments with authors, fetch nearest bookings.
        assertThat(statistics.getPrepareStatementCount() - before).isLessThanOrEqualTo(4);

        entities.clear();
        before = statistics.getPrepareStatementCount();
        assertThat(bookings.getAllByOwner(owner.getId(), BookingState.ALL, 0, 10)).hasSize(5)
                .allSatisfy(dto -> assertThat(dto.item().name()).startsWith("Drill"));
        assertThat(statistics.getPrepareStatementCount() - before).isLessThanOrEqualTo(2);

        entities.clear();
        before = statistics.getPrepareStatementCount();
        assertThat(requests.getOthers(owner.getId())).hasSize(5).allSatisfy(dto ->
                assertThat(dto.items().getFirst().ownerId()).isEqualTo(owner.getId()));
        assertThat(statistics.getPrepareStatementCount() - before).isLessThanOrEqualTo(3);
    }
}
