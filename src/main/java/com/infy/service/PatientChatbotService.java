package com.infy.service;

import com.infy.dto.ChatResponseDTO;

public interface PatientChatbotService {
	
	ChatResponseDTO processMessage(Long patientId,String message);

}
