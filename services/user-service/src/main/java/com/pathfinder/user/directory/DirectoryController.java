package com.pathfinder.user.directory;

import com.pathfinder.user.user.User;
import com.pathfinder.user.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/directory")
@RequiredArgsConstructor
public class DirectoryController {
    private final UserRepository users;
    public record Person(String id, String name, String email, String role) {}
    @GetMapping("/users")
    public List<Person> users(Authentication authentication) {
        String current = authentication.getName();
        return users.findAll().stream()
                .filter(User::isActive)
                .filter(u -> u.getId() != null && !u.getId().toHexString().equals(current))
                .map(u -> new Person(u.getId().toHexString(), u.getName(), u.getEmail(), u.getRole().name()))
                .toList();
    }
}
