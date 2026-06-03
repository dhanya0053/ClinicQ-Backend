package com.infy.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DoctorQueueDTO {
  private Long doctorId;
  private String doctorName;
  private TokenDisplayDTO currentToken;
  private Boolean paused;
  private LocalDateTime pausedAt;
  private Long currentPauseMinutes;
  private List<TokenDisplayDTO> nextTokens;
}

