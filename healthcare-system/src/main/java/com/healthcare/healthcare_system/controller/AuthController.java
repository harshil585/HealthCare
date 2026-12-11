package com.healthcare.healthcare_system.controller;

import com.healthcare.healthcare_system.dto.DoctorRegisterRequest;
import com.healthcare.healthcare_system.dto.GoogleAuthRequest;
import com.healthcare.healthcare_system.dto.LoginRequest;
import com.healthcare.healthcare_system.dto.PatientRegisterRequest;
import com.healthcare.healthcare_system.dto.RegisterRequest;
import com.healthcare.healthcare_system.dto.AuthResponse;
import com.healthcare.healthcare_system.dto.UserDTO;
import com.healthcare.healthcare_system.entity.User;
import com.healthcare.healthcare_system.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication", description = "Register and login endpoints for all roles")
@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    // REGISTER (Public patient self-registration only)
    @PostMapping("/register")
    public UserDTO register(@Valid @RequestBody RegisterRequest request){
        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setPhone(request.getPhone());
        user.setRole("PATIENT");
        return authService.register(user);
    }

    // LOGIN
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request){
        return authService.login(request);   
    }

    @PostMapping("/doctor/register")
    public UserDTO registerDoctor(@Valid @RequestBody DoctorRegisterRequest request) {
        return authService.registerDoctor(request);
    }

    @PostMapping("/patient/register")
    public UserDTO registerPatient(@Valid @RequestBody PatientRegisterRequest request) {
        return authService.registerPatient(request);
    }

    // GOOGLE OAUTH 2.0
    @PostMapping("/google")
    public AuthResponse googleAuth(@Valid @RequestBody GoogleAuthRequest request) {
        return authService.googleLogin(request);
    }
}

