package com.infy.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class QueuePositionDTO {
   private String patientId;
   private String name;
   private String tokenDisplay;
   private Integer position;
   private String status;
   private String doctorName;
   private String department;
   private Boolean paused;
   private Integer estimatedWaitTime;
   private LocalDateTime timestamp;


}