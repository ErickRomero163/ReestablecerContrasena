/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.example.demo.controller;

/**
 *
 * @author erick
 */
import com.example.demo.dto.ApiMessage;
import com.example.demo.dto.PasswordResetRequestDto;
import com.example.demo.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import com.example.demo.dto.PasswordResetConfirmDto;
@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    private final PasswordResetService service;
    

    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }
    

    @PostMapping("/request")
    public ApiMessage request(@RequestBody PasswordResetRequestDto dto, HttpServletRequest req) {
        return service.requestReset(dto, clientIp(req), userAgent(req));
    }

    private String userAgent(HttpServletRequest req) {
        String ua = req.getHeader("User-Agent");
        return ua == null ? "" : ua;
    }

    private String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
    @PostMapping("/confirm")
public ApiMessage confirm(@RequestBody PasswordResetConfirmDto dto, HttpServletRequest req) {
    return service.confirmReset(dto, clientIp(req), userAgent(req));
}
}