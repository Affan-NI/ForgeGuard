package com.jmi.pdm.service;

import com.jmi.pdm.domain.AppUser;
import com.jmi.pdm.dto.Dtos.UserDto;
import com.jmi.pdm.dto.Dtos.UserRequest;
import com.jmi.pdm.repository.jpa.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<UserDto> list() {
        return users.findAll().stream().map(UserDto::from).toList();
    }

    @Transactional
    public UserDto create(UserRequest req) {
        String username = req.username().trim();
        if (users.existsByUsername(username)) {
            throw new IllegalStateException("Username '" + username + "' already exists");
        }
        AppUser u = new AppUser(username, encoder.encode(req.password()), req.fullName(), req.role());
        return UserDto.from(users.save(u));
    }

    @Transactional
    public void delete(Long id, String currentUsername) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " not found"));
        if (u.getUsername().equals(currentUsername)) {
            throw new IllegalStateException("You cannot delete your own account");
        }
        users.delete(u);
    }
}
