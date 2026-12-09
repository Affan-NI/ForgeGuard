package com.jmi.pdm;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.domain.Role;
import com.jmi.pdm.security.JwtService;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static PdmProperties props(String secret, long minutes) {
        PdmProperties p = new PdmProperties();
        p.getJwt().setSecret(secret);
        p.getJwt().setExpirationMinutes(minutes);
        return p;
    }

    private static final String SECRET = "0123456789012345678901234567890123456789";

    @Test
    void roundTripKeepsSubjectAndRole() {
        JwtService jwt = new JwtService(props(SECRET, 60));
        String token = jwt.generate("alice", Role.MAINTENANCE_ENGINEER);
        Claims claims = jwt.parse(token).orElseThrow();
        assertEquals("alice", claims.getSubject());
        assertEquals("MAINTENANCE_ENGINEER", claims.get("role", String.class));
    }

    @Test
    void rejectsTamperedAndExpiredTokens() {
        JwtService jwt = new JwtService(props(SECRET, 60));
        String token = jwt.generate("bob", Role.OPERATOR);
        assertTrue(jwt.parse(token + "x").isEmpty());
        assertTrue(jwt.parse("not-a-jwt").isEmpty());

        JwtService expired = new JwtService(props(SECRET, -1));
        assertTrue(expired.parse(expired.generate("bob", Role.OPERATOR)).isEmpty());
    }

    @Test
    void rejectsShortSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtService(props("too-short", 60)));
    }
}
