package com.infy.service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.infy.dto.ChatResponseDTO;
import com.infy.entity.Appointment;
import com.infy.entity.Doctor;
import com.infy.entity.DoctorSchedule;
import com.infy.entity.Prescription;
import com.infy.entity.PrescriptionItem;
import com.infy.entity.Token;

import com.infy.repository.AppointmentRepository;
import com.infy.repository.DoctorScheduleRepository;
import com.infy.repository.PrescriptionRepository;
import com.infy.repository.TokenRepository;

@Service
public class PatientChatbotServiceImpl implements PatientChatbotService {

  @Autowired
  private AppointmentRepository appointmentRepository;

  @Autowired
  private TokenRepository tokenRepository;

  @Autowired
  private PrescriptionRepository prescriptionRepository;

  @Autowired
  private DoctorScheduleRepository doctorScheduleRepository;

  @Override
  public ChatResponseDTO processMessage(
          Long patientId,
          String message
  ) {

      String msg =
              message.toLowerCase().trim();

      // GREETING
      if(has(msg,
              "hi",
              "hello",
              "hey",
              "good morning"
              )) {

          return success(
                  "Hello, How can I help you today?"
          );
      }

      // TOKEN
      if(has(msg,
              "token",
              "queue",
              "position",
              "my number")) {

          return getToken(patientId);
      }

      // WAIT TIME
      if(has(msg,
              "wait",
              "delay",
              "how long")) {

          return getWaitTime(patientId);
      }
      
   // PAUSE STATUS
      if(has(msg,
              "doctor paused",
              "break")) {

          return getPauseStatus(patientId);
      }
      
      // UPCOMING APPOINTMENT
      if(has(msg,
              "upcoming",
              "future")) {

          return getUpcoming(patientId);
      }
     

      
   // DOCTOR SCHEDULE
      if(has(msg,
              "schedule",
              "available",
              "doctor timing",
              "doctor schedule")) {

          return getDoctorSchedule(msg);
      }
      
     
      // APPOINTMENT STATUS
      if(has(msg,
              "appointment",
              "booking",
              "status")) {

          return getAppointment(patientId);
      }

      // SLOT
      if(has(msg,
              "slot",
              "time")) {

          return getSlot(patientId);
      }

      // PRESCRIPTION
      if(has(msg,
              "prescription",
              "medicine",
              "medicines","meds","medicines to buy")) {

          return getPrescription(patientId);
      }
      
      if(has(msg,
              "advice",
              "doctor advice",
              "recommedation")) {

          return getAdvice(patientId);
      }

      // DIAGNOSIS
      if(has(msg,
              "diagnosis")) {

          return getDiagnosis(patientId);
      }

      // BLOOD PRESSURE
      if(has(msg,
              "blood pressure",
              "bp",
              "bpm")) {

          return getBloodPressure(patientId);
      }

      // HEART RATE
      if(has(msg,
              "heart rate",
              "pulse")) {

          return getHeartRate(patientId);
      }

      // NOW SERVING
      if(has(msg,
              "now serving",
              "current token")) {

          return getNowServing(patientId);
      }

      // CLINIC TIMINGS
      if(has(msg,
              "clinic timing",
              "hours",
              "open")) {

          return success(
                  "Clinic timings are from 7 AM to 6 PM."
          );
      }
      
      if(has(msg,
              "thank u",
              "thanks",
              "thank you")) {

          return success(
                  "It is my pleasure, happy to help."
          );
      }
      
      // DOCTOR
      if(has(msg,
              "doctor",
              "assigned doctor")) {

          return getDoctor(patientId);
      }


      // HELP
      if(has(msg,
              "help",
              "options")) {

          return success(
                  "You can ask about token, wait time, doctor, appointment, schedule and prescription."
          );
      }

      return error(
              "Sorry, I couldn't understand your question."
      );
  }

  // ---------------------------------------------------

  private boolean has(
          String msg,
          String... words
  ) {

      return Arrays.stream(words)
              .anyMatch(msg::contains);
  }

  // ---------------------------------------------------

  private ChatResponseDTO getToken(
          Long patientId
  ) {

      Token token =
              tokenRepository
              .findFirstByPatientIdAndDate(
                              patientId,LocalDate.now()
                      );

      if(token == null) {

          return error(
                  "No active token found."
          );
      }

      return success(
              "Your token is "
                      + token.getTokenDisplay()
                      + ". Queue position is "
                      + token.getPosition()
      );
  }

  // ---------------------------------------------------
  private ChatResponseDTO getWaitTime(Long patientId) {

       Token token = tokenRepository
               .findFirstByPatientIdAndDate(
                       patientId,
                       LocalDate.now()
               );

       if(token == null) {

           return error(
                   "No active token found."
           );
       }

       Integer position = token.getPosition();

       if(position == null) {
           position = 1;
       }

       Doctor doctor = token.getDoctor();

       if(doctor == null) {

           return error(
                   "Doctor not assigned."
           );
       }

       LocalDateTime today = LocalDateTime.now();

       DoctorSchedule schedule =
               doctorScheduleRepository
                       .findByDoctorIdAndDayOfWeek(
                               doctor.getId(),
                               today.getDayOfWeek()
                       );

       if(schedule == null) {

           return error(
                   "Doctor schedule not available today."
           );
       }

       Integer slotDuration =
               schedule.getSlotDuration();

       if(slotDuration == null || slotDuration <= 0) {
           slotDuration = 10;
       }

       int buffer = 5;

       int effectiveSlot =
               slotDuration + buffer;

       long estimatedWaitMinutes =
               (long) Math.max(position - 1, 0)
                       * effectiveSlot;

       long totalPausedMinutes =
               doctor.getTotalPausedMinutes() == null
                       ? 0
                       : doctor.getTotalPausedMinutes();

       estimatedWaitMinutes += totalPausedMinutes;

       if(Boolean.TRUE.equals(doctor.getPaused())
               && doctor.getPausedAt() != null) {

           long currentPauseMinutes =
                   Math.max(
                           0,
                           Duration.between(
                                   doctor.getPausedAt(),
                                   LocalDateTime.now()
                           ).toMinutes()
                   );

           estimatedWaitMinutes +=
                   currentPauseMinutes;
       }

       System.out.println(
               "Position : " + position
       );

       System.out.println(
               "Estimated Wait : "
                       + estimatedWaitMinutes
       );

       return success(
               "Estimated wait time is approximately "
                       + estimatedWaitMinutes
                       + " minutes."
       );
    }
 

  // ---------------------------------------------------

  private ChatResponseDTO getDoctor(
          Long patientId
  ) {

      Appointment appt =
              appointmentRepository
                      .findTopByPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(appt == null) {

          return error(
                  "No doctor assigned."
          );
      }

      return success(
              "Your doctor is "
                      + appt.getDoctor().getName()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getDoctorSchedule(
          String msg
  ) {

      String doctorName =
              extractDoctorName(msg);

      if(doctorName == null) {

          return error(
                  "Please provide doctor name."
          );
      }

      List<DoctorSchedule> schedules =
              doctorScheduleRepository
                      .findByDoctor_NameIgnoreCase(
                              doctorName
                      );

      if(schedules.isEmpty()) {

          return error(
                  "No schedule found for"
                          + doctorName
          );
      }

      StringBuilder sb =
              new StringBuilder();

      sb.append("")
              .append(doctorName)
              .append(" schedule:\n");

      for(DoctorSchedule s : schedules) {

          sb.append(s.getDayOfWeek())
                  .append(" : ")
                  .append(s.getStartTime())
                  .append(" - ")
                  .append(s.getEndTime())
                  .append("\n");
      }

      return success(
              sb.toString()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getPauseStatus(
          Long patientId
  ) {

      Appointment appt =
              appointmentRepository
                      .findTopByPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(appt == null) {

          return error(
                  "No doctor assigned."
          );
      }

      if(Boolean.TRUE.equals(
              appt.getDoctor().getPaused())) {

          long mins = 0;

          if(appt.getDoctor().getPausedAt() != null) {

              mins =
                      Duration.between(
                              appt.getDoctor().getPausedAt(),
                              LocalDateTime.now()
                      ).toMinutes();
          }

          return warning(
                  "Doctor is currently paused for "
                          + mins
                          + " minutes."
          );
      }

      return success(
              "Doctor consultation is active."
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getAppointment(
          Long patientId
  ) {

      Appointment appt =
              appointmentRepository
                      .findTopByPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(appt == null) {

          return error(
                  "No appointment found."
          );
      }

      return success(
              "Appointment status is "
                      + appt.getStatus()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getSlot(
          Long patientId
  ) {

      Appointment appt =
              appointmentRepository
                      .findTopByPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(appt == null
              || appt.getTimeSlot() == null) {

          return error(
                  "No slot assigned."
          );
      }

      return success(
              "Your slot is from "
                      + appt.getTimeSlot().getStartTime()
                      + " to "
                      + appt.getTimeSlot().getEndTime()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getPrescription(
          Long patientId
  ) {

      Prescription p =
              prescriptionRepository
                      .findTopByAppointmentPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(p == null) {

          return error(
                  "Prescription not available."
          );
      }

      StringBuilder response = new StringBuilder();

            response.append("Notes: ")
             .append(p.getNotes())
             .append("\n\n");

     

      response.append("Prescribed Medicines are:\n");

      for(PrescriptionItem med : p.getMedicines()) {

         response.append("- ")
                 .append(med.getMedicineName())
                 .append(" | Dosage: ")
                 .append(med.getDosage())
                 .append(" | Frequency: ")
                 .append(med.getFrequency())
                 .append("\n")
                  .append(" | Duration: ")
                  .append(med.getDuration())
                  .append("\n");
         
      }

      return success(response.toString());   }

  // ---------------------------------------------------

  private ChatResponseDTO getDiagnosis(
          Long patientId
  ) {

      Prescription p =
              prescriptionRepository
                      .findTopByAppointmentPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(p == null) {

          return error(
                  "Diagnosis not available."
          );
      }

      return success(
              "Diagnosis: "
                      + p.getDiagnosis()
      );
  }
  
  private ChatResponseDTO getAdvice(
          Long patientId
  ) {

      Prescription p =
              prescriptionRepository
                      .findTopByAppointmentPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(p == null) {

          return error(
                  "Advice  not available."
          );
      }

      return success(
              "Advice: "
                      + p.getNotes()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getBloodPressure(
          Long patientId
  ) {

      Prescription p =
              prescriptionRepository
                      .findTopByAppointmentPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(p == null) {

          return error(
                  "Blood pressure not available."
          );
      }

      return success(
              "Blood pressure is "
                      + p.getBloodPressure()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getHeartRate(
          Long patientId
  ) {

      Prescription p =
              prescriptionRepository
                      .findTopByAppointmentPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(p == null) {

          return error(
                  "Heart rate not available."
          );
      }

      return success(
              "Heart rate is "
                      + p.getHeartRate()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getNowServing(Long patientId) {

      List<Token> list = tokenRepository.findFirstByPatientIdAndStatus(patientId, "IN_CONSULTATION");
         

      if(list.isEmpty()) {

          return error(
                  "No consultation active currently."
          );
      }

      Token appt =
              list.get(0);

      return success(
              "Currently serving token "
                      + appt.getTokenDisplay()
                      + " with Dr. "
                      + appt.getDoctor().getName()
      );
  }

  // ---------------------------------------------------

  private ChatResponseDTO getUpcoming(
          Long patientId
  ) {

      List<Appointment> list =
              appointmentRepository
                      .findByPatientIdOrderByCreatedAtDesc(
                              patientId
                      );

      if(list.isEmpty()) {

          return error(
                  "No appointments found."
          );
      }

      Appointment appt =
              list.get(0);

      return success(
              "Upcoming appointment is on "
                      + appt.getTimeSlot().getSlotDate() +" at "+ appt.getTimeSlot().getStartTime()
      );
  }


  // ---------------------------------------------------

  private String extractDoctorName(String msg) {

       msg = msg.replace("?", "")
                .replace(".", " ")
                .trim();

       String[] words = msg.split("\\s+");

       for (int i = 0; i < words.length; i++) {

           String word = words[i].toLowerCase();

           if (word.equals("dr") || word.equals("doctor")) {

               if (i + 1 < words.length) {

                   return "Dr. " + capitalize(words[i + 1]);
               }
           }
       }

       for (String word : words) {

           String w = word.toLowerCase();

           if (!w.equals("schedule")
                   && !w.equals("doctor")
                   && !w.equals("dr")
                   && !w.equals("available")
                   && !w.equals("timing")
                   && !w.equals("for")) {

               return "Dr. " + capitalize(word);
           }
       }

       return null;
    }

  // ---------------------------------------------------

  private String capitalize(
          String s
  ) {

      if(s == null || s.isEmpty()) {
          return s;
      }

      return s.substring(0,1).toUpperCase()
              + s.substring(1).toLowerCase();
  }

  // ---------------------------------------------------

  private ChatResponseDTO success(
          String msg
  ) {

      return new ChatResponseDTO(
              msg,
              "SUCCESS",
              List.of(
                      "What is the Token Status?",
                      "Who is my assigned Doctor?",
                      "What is my Appointment Status?"
              )
      );
  }

  private ChatResponseDTO warning(
          String msg
  ) {

      return new ChatResponseDTO(
              msg,
              "WARNING",
              List.of(
                      "Now Serving",
                      "What is my Queue Position?"
              )
      );
  }

  private ChatResponseDTO error(
          String msg
  ) {

      return new ChatResponseDTO(
              msg,
              "ERROR",
              List.of(
                      "Please Help",
                      "Token details",
                      "What is my Appointment Status?"
              )
      );
  }
}