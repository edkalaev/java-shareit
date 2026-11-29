package ru.practicum.shareit.request;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.H2TestDatabase;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.ItemService;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.request.dto.ItemAnswerDto;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserDto;
import ru.practicum.shareit.user.UserRepository;
import ru.practicum.shareit.user.UserService;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@H2TestDatabase
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:shareit-requests;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ItemRequestIntegrationTests {
    private static final String USER_HEADER = "X-Sharer-User-Id";
    private static final LocalDateTime OLDEST = LocalDateTime.of(2027, 1, 10, 12, 0);

    @Autowired
    private ItemRequestService requestService;
    @Autowired
    private ItemService itemService;
    @Autowired
    private UserService userService;
    @Autowired
    private ItemRequestRepository requests;
    @Autowired
    private ItemRepository items;
    @Autowired
    private UserRepository users;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbc;

    private User author;
    private User responder;

    @BeforeEach
    void createUsers() {
        author = users.save(new User(null, "Author", "author@requests.example"));
        responder = users.save(new User(null, "Responder", "responder@requests.example"));
    }

    @AfterEach
    void deleteUsers() {
        userService.getAll().stream().map(UserDto::getId).forEach(userService::delete);
    }

    @Test
    void persistsRequestAndItemsWithAndWithoutAnAnswerLink() throws Exception {
        ItemRequestDto request = createRequest();
        ItemRequest saved = requests.findById(request.id()).orElseThrow();
        assertThat(saved.getRequestor().getId()).isEqualTo(author.getId());
        assertThat(saved.getDescription()).isEqualTo(request.description());
        assertThat(Duration.between(saved.getCreated(), request.created()).abs()).isLessThan(Duration.ofMillis(1));

        ItemDto answer = createItem(responder, "Drill", request.id());
        ItemDto selfAnswer = createItem(author, "Hammer drill", request.id());
        ItemDto ordinary = createItem(responder, "Ladder", null);
        assertThat(answer.getRequestId()).isEqualTo(request.id());
        assertThat(ordinary.getRequestId()).isNull();
        assertThat(items.findById(answer.getId()).orElseThrow().getRequest().getId()).isEqualTo(request.id());
        assertThat(items.findById(ordinary.getId()).orElseThrow().getRequest()).isNull();

        mvc.perform(patch("/items/{id}", answer.getId()).header(USER_HEADER, responder.getId())
                        .contentType(APPLICATION_JSON).content("{\"name\":\"Cordless drill\",\"requestId\":-1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requestId").value(request.id()));
        mvc.perform(get("/items/{id}", answer.getId()).header(USER_HEADER, author.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requestId").value(request.id()));
        assertThat(requestService.getById(responder.getId(), request.id()).items()).containsExactly(
                new ItemAnswerDto(answer.getId(), "Cordless drill", responder.getId()),
                new ItemAnswerDto(selfAnswer.getId(), "Hammer drill", author.getId()));
    }

    @Test
    void rejectsUnknownRequestAndBlankDescriptionWithoutWritingData() throws Exception {
        assertThatThrownBy(() -> createItem(responder, "Drill", -1L))
                .isInstanceOf(NotFoundException.class);
        mvc.perform(post("/items").header(USER_HEADER, responder.getId()).contentType(APPLICATION_JSON)
                        .content("{\"name\":\"Drill\",\"description\":\"Cordless\",\"available\":true,\"requestId\":-1}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").isString());
        mvc.perform(post("/requests").header(USER_HEADER, author.getId()).contentType(APPLICATION_JSON)
                        .content("{\"description\":\"\u2003\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());

        assertThat(items.count()).isZero();
        assertThat(requests.count()).isZero();
    }

    @Test
    void filtersAndSortsOwnAndOtherRequestsWithTheirAnswers() {
        ItemRequest last = requests.save(new ItemRequest(null, "Newest", author, OLDEST.plusDays(1)));
        ItemRequest first = requests.save(new ItemRequest(null, "Oldest", author, OLDEST));
        ItemRequest sameTime = requests.save(new ItemRequest(null, "Also newest", author, last.getCreated()));
        ItemRequest other = requests.save(new ItemRequest(null, "Other", responder, OLDEST));
        ItemDto answer = createItem(responder, "Drill", last.getId());

        List<ItemRequestDto> own = requestService.getOwn(author.getId());
        assertThat(own).extracting(ItemRequestDto::id).containsExactly(sameTime.getId(), last.getId(), first.getId());
        assertThat(own.get(1).items()).containsExactly(new ItemAnswerDto(answer.getId(), "Drill", responder.getId()));
        assertThat(own.getFirst().items()).isEmpty();
        assertThat(requestService.getOthers(responder.getId())).isEqualTo(own);
        assertThat(requestService.getOthers(author.getId())).extracting(ItemRequestDto::id)
                .containsExactly(other.getId());
    }

    @Test
    void reappliesSchemaAndKeepsLinksAndForeignKeyChecks() {
        ItemRequestDto request = createRequest();
        ItemDto answer = createItem(responder, "Drill", request.id());
        var schema = new ResourceDatabasePopulator(
                new ClassPathResource("schema.sql"), new ClassPathResource("schema-h2.sql"));

        schema.execute(dataSource);
        schema.execute(dataSource);

        assertThat(requestService.getById(author.getId(), request.id()).items())
                .containsExactly(new ItemAnswerDto(answer.getId(), "Drill", responder.getId()));
        assertThatThrownBy(() -> jdbc.update("update items set request_id = -1 where id = ?", answer.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update requests set requestor_id = -1 where id = ?", request.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletesAuthorsRequestsAndKeepsAnotherOwnersItem() throws Exception {
        ItemRequestDto request = createRequest();
        ItemDto answer = createItem(responder, "Drill", request.id());
        ItemDto selfAnswer = createItem(author, "Hammer drill", request.id());
        ItemRequest remaining = requests.save(new ItemRequest(null, "Other", responder, OLDEST));

        mvc.perform(delete("/users/{id}", author.getId())).andExpect(status().isOk());

        assertThat(requests.findById(request.id())).isEmpty();
        assertThat(requests.findById(remaining.getId())).isPresent();
        assertThat(items.findById(selfAnswer.getId())).isEmpty();
        assertThat(items.findById(answer.getId()).orElseThrow().getRequest()).isNull();
        mvc.perform(get("/requests/{id}", request.id()).header(USER_HEADER, responder.getId()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/items/{id}", answer.getId()).header(USER_HEADER, responder.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requestId").doesNotHaveJsonPath());
    }

    private ItemRequestDto createRequest() {
        return requestService.create(author.getId(), new ItemRequestCreateDto("Need a drill"));
    }

    private ItemDto createItem(User owner, String name, Long requestId) {
        return itemService.create(owner.getId(), new ItemDto(null, name, "Power tool", true, requestId));
    }
}
