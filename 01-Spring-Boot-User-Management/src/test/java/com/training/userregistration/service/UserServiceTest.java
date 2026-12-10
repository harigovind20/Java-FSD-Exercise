package com.training.userregistration.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.training.userregistration.dto.RegisterRequest;
import com.training.userregistration.dto.UpdateUserRequest;
import com.training.userregistration.exception.DuplicateEmailException;
import com.training.userregistration.exception.ResourceNotFoundException;
import com.training.userregistration.model.Status;
import com.training.userregistration.model.User;
import com.training.userregistration.repository.UserRepository;

class UserServiceTest {

    private final Map<String, User> users = new HashMap<>();
    private final UserRepository userRepository = mock(UserRepository.class);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final UserService userService = new UserService(userRepository, passwordEncoder);

    @BeforeEach
    void configureRepository() {
        users.clear();
        when(userRepository.findAll()).thenAnswer(invocation -> new ArrayList<>(users.values()));
        when(userRepository.findById(any(String.class)))
                .thenAnswer(invocation -> Optional.ofNullable(users.get(invocation.getArgument(0))));
        when(userRepository.existsByEmailIgnoreCase(any(String.class)))
                .thenAnswer(invocation -> users.values().stream()
                .anyMatch(user -> user.getEmail().equalsIgnoreCase(invocation.getArgument(0))));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot(any(String.class), any(String.class)))
                .thenAnswer(invocation -> users.values().stream()
                        .anyMatch(user -> user.getEmail().equalsIgnoreCase(invocation.getArgument(0))
                                && !user.getId().equals(invocation.getArgument(1))));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            if (user.getId() == null) {
                user.setId("user-" + (users.size() + 1));
            }
            users.put(user.getId(), user);
            return user;
        });
    }

    @Test
    void registerNormalizesEmailAndReturnsCreatedUser() {
        RegisterRequest request = createUser("  Person@Example.com ");

        var response = userService.register(request);

        assertEquals("user-1", response.id());
        assertEquals("Person", response.firstName());
        assertEquals("Example", response.lastName());
        assertEquals("person@example.com", response.email());
        assertEquals("1234567890", response.mobileNumber());
        assertEquals(Status.ACTIVE, response.status());
        assertTrue(passwordEncoder.matches("StrongPass1!", users.get(response.id()).getPassword()));
    }

    @Test
    void registerRejectsDuplicateEmailRegardlessOfCase() {
        userService.register(createUser("person@example.com"));

        assertThrows(DuplicateEmailException.class,
            () -> userService.register(createUser("PERSON@EXAMPLE.COM")));
    }

    @Test
    void updateChangesStatusAndKeepsSameEmail() {
        String id = userService.register(createUser("person@example.com")).id();
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("Updated");
        request.setLastName("Name");
        request.setEmail("PERSON@example.com");
        request.setMobileNumber("1234567890");
        request.setStatus(Status.INACTIVE);

        var response = userService.updateUser(id, request);

        assertEquals("Updated", response.firstName());
        assertEquals("person@example.com", response.email());
        assertEquals(Status.INACTIVE, response.status());
    }

    @Test
    void getUserByIdThrowsWhenUserDoesNotExist() {
        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById("missing"));
    }

    private RegisterRequest createUser(String email) {
        RegisterRequest user = new RegisterRequest();
        user.setFirstName("Person");
        user.setLastName("Example");
        user.setEmail(email);
        user.setPassword("StrongPass1!");
        user.setMobileNumber("1234567890");
        return user;
    }
}
