package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import ru.practicum.shareit.exception.ConflictException;
import ru.practicum.shareit.exception.NotFoundException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTests {
    @Mock
    private UserRepository users;
    @InjectMocks
    private UserServiceImpl service;

    private final User ann = new User(3L, "Ann", "Ann@example.org");

    @Test
    void createsWithGeneratedIdAndOriginalEmailCasing() {
        when(users.save(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            assertThat(user.getId()).isNull();
            user.setId(3L);
            return user;
        });
        UserDto result = service.create(new UserDto(99L, ann.getName(), ann.getEmail()));
        verify(users).findByEmailIgnoreCase(ann.getEmail());
        assertThat(result.getId()).isEqualTo(3L);
        assertThat(result.getEmail()).isEqualTo("Ann@example.org");
    }

    @Test
    void refusesCaseInsensitiveDuplicateBeforeAnyWrite() {
        String duplicate = "ann@example.org";
        when(users.findByEmailIgnoreCase(duplicate)).thenReturn(Optional.of(ann));
        assertThatThrownBy(() -> service.create(new UserDto(null, "Another", duplicate)))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).save(any());
    }

    @Test
    void patchesOnlyProvidedFieldsAndAllowsOwnEmail() {
        when(users.findForUpdate(3L)).thenReturn(Optional.of(ann));
        when(users.findByEmailIgnoreCase("ann@example.org")).thenReturn(Optional.of(ann));
        assertThat(service.update(3L, new UserDto(null, "Anna", null)).getEmail()).isEqualTo(ann.getEmail());
        UserDto result = service.update(3L, new UserDto(null, null, "ann@example.org"));
        assertThat(result.getName()).isEqualTo("Anna");
        assertThat(result.getEmail()).isEqualTo("ann@example.org");
    }

    @Test
    void readsListsAndDeletesLockedUser() {
        when(users.findById(3L)).thenReturn(Optional.of(ann));
        when(users.findAll(Sort.by("id"))).thenReturn(List.of(ann));
        when(users.findForUpdate(3L)).thenReturn(Optional.of(ann));
        assertThat(service.getById(3L).getEmail()).isEqualTo(ann.getEmail());
        assertThat(service.getAll()).extracting(UserDto::getId).containsExactly(3L);
        service.delete(3L);
        verify(users).delete(ann);
    }

    @Test
    void missingUserCannotBeReadUpdatedOrDeleted() {
        assertThatThrownBy(() -> service.getById(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(7, new UserDto())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(NotFoundException.class);
        verify(users, never()).delete(any(User.class));
    }
}
