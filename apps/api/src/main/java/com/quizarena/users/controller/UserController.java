package com.quizarena.users.controller;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
public class UserController {
    @GetMapping("/api/mi")
    public Map<String,String> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("id",jwt.getSubject(),"player","Player-"+com.quizarena.attempts.service.GuestIdentity.hash(jwt.getSubject()).substring(0,10));
    }
}
