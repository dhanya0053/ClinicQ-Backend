package com.infy.api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import com.infy.dto.ChatRequestDTO;
import com.infy.dto.ChatResponseDTO;
import com.infy.entity.Patient;
import com.infy.entity.User;
import com.infy.exception.InfyHospitalException;
import com.infy.repository.PatientRepository;
import com.infy.repository.UserRepository;
import com.infy.service.PatientChatbotService;

@RestController
@RequestMapping("/patient")
@CrossOrigin(origins = "http://localhost:3000")
public class PatientChatbotApi {

    @Autowired
    private PatientChatbotService patientChatbotService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    private Long getLoggedInPatientId() throws InfyHospitalException {

        Authentication auth =
                SecurityContextHolder.getContext().getAuthentication();

        String email = auth.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new InfyHospitalException("Service.USER_NOT_FOUND"));

        Patient patient = patientRepository.findByUser(user);

        return patient.getId();
    }

    @PreAuthorize("hasRole('PATIENT')")
    @PostMapping("/chatbot")
    public ResponseEntity<ChatResponseDTO> askQuestion(
            @RequestBody ChatRequestDTO request)
            throws InfyHospitalException {

        Long patientId = getLoggedInPatientId();

        ChatResponseDTO response =
                patientChatbotService.processMessage(
                        patientId,
                        request.getMessage());

        return new ResponseEntity<>(
                response,
                HttpStatus.OK);
    }
}