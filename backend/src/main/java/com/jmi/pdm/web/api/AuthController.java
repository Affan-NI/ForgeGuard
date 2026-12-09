package com.jmi.pdm.web.api;

import com.jmi.pdm.domain.AppUser;
import com.jmi.pdm.dto.Dtos.LoginRequest;
import com.jmi.pdm.dto.Dtos.LoginResponse;
import com.jmi.pdm.dto.Dtos.UserDto;
import com.jmi.pdm.repository.jpa.UserRepository;
import com.jmi.pdm.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository users;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService, UserRepository users) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.users = users;
    }

    /** Exchanges credentials for a bearer token (used by scripts, devices and API clients). */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        // throws AuthenticationException (-> 401) on bad credentials or disabled account
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.username(), req.password()));
        AppUser u = users.findByUsername(req.username()).orElseThrow();
        String token = jwtService.generate(u.getUsername(), u.getRole());
        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds(),
                u.getUsername(), u.getFullName(), u.getRole());
    }

    @GetMapping("/me")
    public UserDto me(Authentication authentication) {
        AppUser u = users.findByUsername(authentication.getName()).orElseThrow();
        return UserDto.from(u);
    }
}
