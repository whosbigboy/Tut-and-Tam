package com.whosbigboy.tutandtam.controller;

import com.whosbigboy.tutandtam.dto.AuthDtos;
import com.whosbigboy.tutandtam.dto.ManagerDtos;
import com.whosbigboy.tutandtam.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Validated
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/tourist/contract-check")
    public AuthDtos.ContractAuthResponse checkContract(@Valid @RequestBody AuthDtos.ContractAuthRequest request) {
        return authService.checkContract(request.contractNumber());
    }

    @PostMapping("/tourist/login")
    public AuthDtos.LoginResponse touristLogin(@Valid @RequestBody AuthDtos.TouristLoginRequest request) {
        return authService.authenticateTourist(request);
    }

    @PostMapping("/guide/login")
    public AuthDtos.LoginResponse guideLogin(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.authenticateGuide(request.email(), request.password());
    }

    @PostMapping("/manager/login")
    public AuthDtos.LoginResponse managerLogin(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.authenticateManager(request.email(), request.password());
    }

    @GetMapping("/tours")
    public List<Map<String, Object>> publicTours() {
        return authService.listPublicTours();
    }

    /** Справочник статусов журнала для UI и бота (единый словарь бэкенда). */
    @GetMapping("/statuses")
    public List<Map<String, Object>> statuses() {
        return java.util.Arrays.stream(com.whosbigboy.tutandtam.service.JournalStatus.values())
                .map(status -> Map.<String, Object>of("code", status.code(), "label", status.label(),
                        "color", status.color()))
                .toList();
    }
}
