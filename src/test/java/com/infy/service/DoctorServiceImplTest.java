package com.infy.service;

import com.infy.dto.PrescriptionDTO;
import com.infy.dto.PrescriptionItemDTO;
import com.infy.dto.TokenDTO;
import com.infy.entity.*;
import com.infy.exception.InfyHospitalException;
import com.infy.models.*;
import com.infy.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoctorServiceImplTest {

  @InjectMocks
  private DoctorServiceImpl doctorService;

  @Mock private DoctorRepository doctorRepository;
  @Mock private TokenRepository tokenRepository;
  @Mock private AppointmentRepository appointmentRepository;
  @Mock private PrescriptionRepository prescriptionRepository;

  private Doctor doctor;
  private Token token;
  private Appointment appointment;

  @BeforeEach
  void setUp() {
      doctor = new Doctor();
      doctor.setId(1L);
      doctor.setName("Dr. Smith");
      doctor.setPaused(false);
      doctor.setTotalPausedMinutes(0L);

      appointment = new Appointment();
      appointment.setId(1L);
      appointment.setStatus(AppointmentStatus.IN_CONSULTATION);

      token = new Token();
      token.setId(1L);
      token.setDoctor(doctor);
      token.setStatus(TokenStatus.WAITING);
      token.setPosition(1);
      token.setCheckInTime(LocalDateTime.now());
      token.setAppointment(appointment);
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getDailySchedule()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getDailySchedule_Success() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(tokenRepository.findByDoctorAndCheckInTimeBetweenOrderByPositionAsc(any(), any(), any()))
              .thenReturn(List.of(token));

      List<TokenDTO> result = doctorService.getDailySchedule(1L);

      assertFalse(result.isEmpty());
  }

  @Test
  void getDailySchedule_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.getDailySchedule(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void getDailySchedule_NoTokensToday_ReturnsEmpty() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(tokenRepository.findByDoctorAndCheckInTimeBetweenOrderByPositionAsc(any(), any(), any()))
              .thenReturn(Collections.emptyList());

      List<TokenDTO> result = doctorService.getDailySchedule(1L);

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getCurrentQueue()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getCurrentQueue_ReturnsWaitingAndInConsultation() throws InfyHospitalException {
      Token waiting = new Token();
      waiting.setStatus(TokenStatus.WAITING);
      waiting.setDoctor(doctor);
      waiting.setPosition(1);

      Token inConsult = new Token();
      inConsult.setStatus(TokenStatus.IN_CONSULTATION);
      inConsult.setDoctor(doctor);
      inConsult.setPosition(0);

      Token completed = new Token();
      completed.setStatus(TokenStatus.COMPLETED);

      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(tokenRepository.findByDoctorAndCheckInTimeBetweenOrderByPositionAsc(any(), any(), any()))
              .thenReturn(List.of(waiting, inConsult, completed));

      List<TokenDTO> result = doctorService.getCurrentQueue(1L);

      assertEquals(2, result.size());
  }

  @Test
  void getCurrentQueue_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.getCurrentQueue(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // updateTokenStatus()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void updateTokenStatus_ToInConsultation_Success() throws InfyHospitalException {
      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());

      doctorService.updateTokenStatus(1L, "IN_CONSULTATION");

      assertEquals(TokenStatus.IN_CONSULTATION, token.getStatus());
      assertEquals(AppointmentStatus.IN_CONSULTATION, appointment.getStatus());
      assertEquals(0, token.getPosition());
  }

  @Test
  void updateTokenStatus_ToCompleted_Success() throws InfyHospitalException {
      token.setStatus(TokenStatus.IN_CONSULTATION);
      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(prescriptionRepository.findByAppointmentId(1L)).thenReturn(Optional.empty());
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());

      doctorService.updateTokenStatus(1L, "COMPLETED");

      assertEquals(AppointmentStatus.COMPLETED, appointment.getStatus());
      assertEquals(0, token.getPosition());
  }

  @Test
  void updateTokenStatus_ToCompleted_FinalizesPrescription() throws InfyHospitalException {
      Prescription prescription = new Prescription();
      prescription.setStatus(PrescriptionStatus.DRAFT);

      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(prescriptionRepository.findByAppointmentId(1L)).thenReturn(Optional.of(prescription));
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());

      doctorService.updateTokenStatus(1L, "COMPLETED");

      assertEquals(PrescriptionStatus.FINAL, prescription.getStatus());
  }

  @Test
  void updateTokenStatus_ToNoShow_Success() throws InfyHospitalException {
      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());

      doctorService.updateTokenStatus(1L, "NO_SHOW");

      assertEquals(AppointmentStatus.NO_SHOW, appointment.getStatus());
      assertEquals(0, token.getPosition());
  }

  @Test
  void updateTokenStatus_TokenNotFound_ThrowsException() {
      when(tokenRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.updateTokenStatus(99L, "COMPLETED"));
      assertEquals("Service.NO_TOKEN_FOUND", ex.getMessage());
  }

  @Test
  void updateTokenStatus_AppointmentNotFound_ThrowsException() {
      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(appointmentRepository.findById(1L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.updateTokenStatus(1L, "COMPLETED"));
      assertEquals("Service.APPOINTMENT_NOT_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // saveOrUpdatePrescription()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void saveOrUpdatePrescription_NewPrescription_Success() throws InfyHospitalException {
      PrescriptionDTO dto = buildPrescriptionDTO();
      appointment.setStatus(AppointmentStatus.IN_CONSULTATION);

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(prescriptionRepository.findByAppointmentId(1L)).thenReturn(Optional.empty());

      assertDoesNotThrow(() -> doctorService.saveOrUpdatePrescription(dto));
      verify(prescriptionRepository).save(any(Prescription.class));
  }

  @Test
  void saveOrUpdatePrescription_UpdateDraft_Success() throws InfyHospitalException {
      PrescriptionDTO dto = buildPrescriptionDTO();
      appointment.setStatus(AppointmentStatus.IN_CONSULTATION);

      Prescription existing = new Prescription();
      existing.setStatus(PrescriptionStatus.DRAFT);
      existing.setMedicines(new ArrayList<>());
      existing.setAppointment(appointment);

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(prescriptionRepository.findByAppointmentId(1L)).thenReturn(Optional.of(existing));

      assertDoesNotThrow(() -> doctorService.saveOrUpdatePrescription(dto));
      verify(prescriptionRepository).save(any(Prescription.class));
  }

  @Test
  void saveOrUpdatePrescription_AppointmentNotFound_ThrowsException() {
      PrescriptionDTO dto = buildPrescriptionDTO();
      when(appointmentRepository.findById(1L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.saveOrUpdatePrescription(dto));
      assertEquals("Service.APPOINTMENT_NOT_FOUND", ex.getMessage());
  }

  @Test
  void saveOrUpdatePrescription_AppointmentBooked_ThrowsException() {
      PrescriptionDTO dto = buildPrescriptionDTO();
      appointment.setStatus(AppointmentStatus.BOOKED);
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.saveOrUpdatePrescription(dto));
      assertEquals("Service.CANNOT_ADD_PRESCRIPTION", ex.getMessage());
  }

  @Test
  void saveOrUpdatePrescription_AppointmentCancelled_ThrowsException() {
      PrescriptionDTO dto = buildPrescriptionDTO();
      appointment.setStatus(AppointmentStatus.CANCELLED);
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.saveOrUpdatePrescription(dto));
      assertEquals("Service.CANNOT_ADD_PRESCRIPTION", ex.getMessage());
  }

  @Test
  void saveOrUpdatePrescription_FinalPrescription_ThrowsException() {
      PrescriptionDTO dto = buildPrescriptionDTO();
      appointment.setStatus(AppointmentStatus.IN_CONSULTATION);

      Prescription existing = new Prescription();
      existing.setStatus(PrescriptionStatus.FINAL);

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(prescriptionRepository.findByAppointmentId(1L)).thenReturn(Optional.of(existing));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.saveOrUpdatePrescription(dto));
      assertEquals("Service.CANNOT_UPDATE_FINAL_PRESCRIPTION", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // pauseDoctor()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void pauseDoctor_Success() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      doctorService.pauseDoctor(1L);

      assertTrue(doctor.getPaused());
      assertNotNull(doctor.getPausedAt());
      verify(doctorRepository).save(doctor);
  }

  @Test
  void pauseDoctor_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.pauseDoctor(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void pauseDoctor_AlreadyPaused_ThrowsException() {
      doctor.setPaused(true);
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.pauseDoctor(1L));
      assertEquals("Service.DOCTOR_ALREADY_PAUSED", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // resumeDoctor()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void resumeDoctor_Success() throws InfyHospitalException {
      doctor.setPaused(true);
      doctor.setPausedAt(LocalDateTime.now().minusMinutes(15));
      doctor.setTotalPausedMinutes(0L);
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      doctorService.resumeDoctor(1L);

      assertFalse(doctor.getPaused());
      assertNull(doctor.getPausedAt());
      assertTrue(doctor.getTotalPausedMinutes() >= 14);
      verify(doctorRepository).save(doctor);
  }

  @Test
  void resumeDoctor_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.resumeDoctor(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void resumeDoctor_NotPaused_ThrowsException() {
      doctor.setPaused(false);
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> doctorService.resumeDoctor(1L));
      assertEquals("Service.DOCTOR_NOT_PAUSED", ex.getMessage());
  }

  @Test
  void resumeDoctor_AccumulatesTotalPausedMinutes() throws InfyHospitalException {
      doctor.setPaused(true);
      doctor.setPausedAt(LocalDateTime.now().minusMinutes(10));
      doctor.setTotalPausedMinutes(20L); // already had 20 min paused
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      doctorService.resumeDoctor(1L);

      assertTrue(doctor.getTotalPausedMinutes() >= 29); // 20 + ~10
  }

  // ─────────────────────────────────────────────────────────────────────────
  // Helper
  // ─────────────────────────────────────────────────────────────────────────

  private PrescriptionDTO buildPrescriptionDTO() {
      PrescriptionDTO dto = new PrescriptionDTO();
      dto.setAppointmentId(1L);
      dto.setDiagnosis("Fever");
      dto.setNotes("Rest well");
      dto.setHeartRate("72 bpm");
      dto.setBloodPressure("120/80");

      PrescriptionItemDTO item = new PrescriptionItemDTO();
      item.setMedicineName("Paracetamol");
      item.setDosage("500mg");
      item.setFrequency("Twice a day");
      item.setDuration("5 days");

      dto.setMedicines(List.of(item));
      return dto;
  }
}