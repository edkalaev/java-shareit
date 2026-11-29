package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.exception.ConflictException;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
class UserControllerTests {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private UserService users;
    private final UserDto ann = new UserDto(4L, "Ann", "a@example.org");

    @Test
    void createsUserAndMapsConflictTo409() throws Exception {
        when(users.create(argThat(dto -> "Ann".equals(dto.getName()) && "a@example.org".equals(dto.getEmail()))))
                .thenReturn(ann).thenThrow(new ConflictException("Email is already in use"));
        var request = post("/users").contentType(APPLICATION_JSON)
                .content("{\"name\":\"Ann\",\"email\":\"a@example.org\"}");
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(4));
        mvc.perform(request).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email is already in use"));
    }

    @Test
    void acceptsNameOnlyPatch() throws Exception {
        when(users.update(eq(4L), argThat(dto -> "Ann".equals(dto.getName()) && dto.getEmail() == null)))
                .thenReturn(ann);
        mvc.perform(patch("/users/4").contentType(APPLICATION_JSON).content("{\"name\":\"Ann\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("a@example.org"));
    }

    @Test
    void listsReadsAndDeletesById() throws Exception {
        when(users.getAll()).thenReturn(List.of(ann));
        when(users.getById(4)).thenReturn(ann);
        mvc.perform(get("/users")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(4));
        mvc.perform(get("/users/4")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ann"));
        mvc.perform(delete("/users/4")).andExpect(status().isOk()).andExpect(content().string(""));
        verify(users).delete(4);
    }
}
