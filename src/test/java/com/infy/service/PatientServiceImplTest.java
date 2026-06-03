package com.infy.service;

import com.infy.dto.*;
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
class PatientServiceImplTest {

  @InjectMocks
  private PatientServiceImpl patientService;

  @Mock private AppointmentRepository appointmentRepository;
  @Mock private DoctorRepository doctorRepository;
  @Mock private TimeSlotRepository timeSlotRepository;
  @Mock private PatientRepository patientRepository;
  @Mock private AdminRepository adminRepository;
  @Mock private TokenRepository tokenRepository;
  @Mock private PrescriptionRepository prescriptionRepository;
  @Mock private DoctorScheduleRepository doctorScheduleRepository;

  private Doctor doctor;
  private Patient patient;
  private TimeSlot timeSlot;
  private Appointment appointment;
  private Admin admin;
  private Token token;

  @BeforeEach
  void setUp() {
      User user = new User();
      user.setEmail("doc@clinic.com");

      doctor = new Doctor();
      doctor.setId(1L);
      doctor.setName("Dr. Smith");
      doctor.setDepartment(Department.CARDIOLOGY);
      doctor.setUser(user);
      doctor.setPaused(false);
      doctor.setTotalPausedMinutes(0L);

      patient = new Patient();
      patient.setId(1L);
      patient.setName("Jane Doe");
      patient.setPhone("9876543210");

      timeSlot = new TimeSlot();
      timeSlot.setId(1L);
      timeSlot.setDoctor(doctor);
      timeSlot.setSlotDate(LocalDate.now().plusDays(1));
      timeSlot.setStartTime(LocalTime.of(10, 0));
      timeSlot.setEndTime(LocalTime.of(10, 30));
      timeSlot.setBooked(false);

      appointment = new Appointment();
      appointment.setId(1L);
      appointment.setPatient(patient);
      appointment.setDoctor(doctor);
      appointment.setTimeSlot(timeSlot);
      appointment.setStatus(AppointmentStatus.BOOKED);
      appointment.setCreatedAt(LocalDateTime.now());

      admin = new Admin();
      admin.setCancellationCutoffHours(2);
      admin.setMaxDaysInAdvance(7);
      admin.setMaxPatientsPerSlot(10);

      token = new Token();
      token.setId(1L);
      token.setPatient(patient);
      token.setDoctor(doctor);
      token.setStatus(TokenStatus.WAITING);
      token.setPosition(2);
      token.setTokenDisplay("CD1-001");
      token.setCheckInTime(LocalDateTime.now());
      token.setDate(LocalDate.now());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getDoctorsByDepartment()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getDoctorsByDepartment_Success() throws InfyHospitalException {
      when(doctorRepository.findByDepartment(Department.CARDIOLOGY)).thenReturn(List.of(doctor));

      List<DoctorDTO> result = patientService.getDoctorsByDepartment(Department.CARDIOLOGY);

      assertFalse(result.isEmpty());
      assertEquals(1, result.size());
  }

  @Test
  void getDoctorsByDepartment_NoDoctors_ReturnsEmptyList() throws InfyHospitalException {
      when(doctorRepository.findByDepartment(Department.ORTHOPEDICS)).thenReturn(Collections.emptyList());

      List<DoctorDTO> result = patientService.getDoctorsByDepartment(Department.ORTHOPEDICS);

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getDoctorById()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getDoctorById_Success() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      DoctorDTO result = patientService.getDoctorById(1L);

      assertNotNull(result);
  }

  @Test
  void getDoctorById_NotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getDoctorById(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getAllSlots()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getAllSlots_Success() throws InfyHospitalException {
      when(timeSlotRepository.findByDoctorIdAndSlotDate(1L, LocalDate.now()))
              .thenReturn(List.of(timeSlot));

      List<TimeSlotDTO> result = patientService.getAllSlots(1L, LocalDate.now());

      assertFalse(result.isEmpty());
  }

  @Test
  void getAllSlots_NoSlots_ReturnsEmptyList() throws InfyHospitalException {
      when(timeSlotRepository.findByDoctorIdAndSlotDate(1L, LocalDate.now()))
              .thenReturn(Collections.emptyList());

      List<TimeSlotDTO> result = patientService.getAllSlots(1L, LocalDate.now());

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // bookAppointment()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void bookAppointment_Success() throws InfyHospitalException {
      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(1L)).thenReturn(Optional.of(timeSlot));
      when(appointmentRepository.findConflictingAppointments(anyLong(), any(), any()))
              .thenReturn(Optional.empty());
      when(appointmentRepository.save(any(Appointment.class))).thenReturn(appointment);

      Long id = patientService.bookAppointment(1L, 1L, 1L, "Checkup");

      assertEquals(1L, id);
      assertTrue(timeSlot.getBooked());
  }

  @Test
  void bookAppointment_PatientNotFound_ThrowsException() {
      when(patientRepository.findById(99L)).thenReturn(Optional.empty());

      assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(99L, 1L, 1L, "reason"));
  }

  @Test
  void bookAppointment_DoctorNotFound_ThrowsException() {
      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 99L, 1L, "reason"));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void bookAppointment_SlotNotFound_ThrowsException() {
      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 1L, 99L, "reason"));
      assertEquals("Service.NO_TIMESLOT_FOUND", ex.getMessage());
  }

  @Test
  void bookAppointment_ConflictingAppointment_ThrowsException() {
      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(1L)).thenReturn(Optional.of(timeSlot));
      when(appointmentRepository.findConflictingAppointments(anyLong(), any(), any()))
              .thenReturn(Optional.of(appointment));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 1L, 1L, "reason"));
      assertEquals("Service.PATIENT_ALREADY_HAS_APPOINTMENT_AT_THIS_TIME", ex.getMessage());
  }

  @Test
  void bookAppointment_PastSlot_ThrowsException() {
      timeSlot.setSlotDate(LocalDate.now().minusDays(1));
      timeSlot.setStartTime(LocalTime.of(9, 0));

      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(1L)).thenReturn(Optional.of(timeSlot));
      when(appointmentRepository.findConflictingAppointments(anyLong(), any(), any()))
              .thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 1L, 1L, "reason"));
      assertEquals("Service.CANNOT_BOOK_PAST_APPOINTMENT", ex.getMessage());
  }

  @Test
  void bookAppointment_SlotBelongsToDifferentDoctor_ThrowsException() {
      Doctor otherDoctor = new Doctor();
      otherDoctor.setId(99L);
      timeSlot.setDoctor(otherDoctor);

      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(1L)).thenReturn(Optional.of(timeSlot));
      when(appointmentRepository.findConflictingAppointments(anyLong(), any(), any()))
              .thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 1L, 1L, "reason"));
      assertEquals("Service.SLOT_DOES_NOT_BELONG_TO_DOCTOR", ex.getMessage());
  }

  @Test
  void bookAppointment_SlotAlreadyBooked_ThrowsException() {
      timeSlot.setBooked(true);

      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(timeSlotRepository.findById(1L)).thenReturn(Optional.of(timeSlot));
      when(appointmentRepository.findConflictingAppointments(anyLong(), any(), any()))
              .thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.bookAppointment(1L, 1L, 1L, "reason"));
      assertEquals("Service.ALREADY_BOOKED", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getUpcomingAppointments()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getUpcomingAppointments_Success() throws InfyHospitalException {
      when(appointmentRepository.findByPatientId(1L)).thenReturn(List.of(appointment));

      List<AppointmentDTO> result = patientService.getUpcomingAppointments(1L);

      assertEquals(1, result.size());
  }

  @Test
  void getUpcomingAppointments_NoBookedAppointments_ReturnsEmpty() throws InfyHospitalException {
      appointment.setStatus(AppointmentStatus.CANCELLED);
      when(appointmentRepository.findByPatientId(1L)).thenReturn(List.of(appointment));

      List<AppointmentDTO> result = patientService.getUpcomingAppointments(1L);

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getAllAppointments()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getAllAppointments_Success() throws InfyHospitalException {
      when(appointmentRepository.findByPatientId(1L)).thenReturn(List.of(appointment));

      List<AppointmentDTO> result = patientService.getAllAppointments(1L);

      assertFalse(result.isEmpty());
  }

  @Test
  void getAllAppointments_NoAppointments_ReturnsEmpty() throws InfyHospitalException {
      when(appointmentRepository.findByPatientId(1L)).thenReturn(Collections.emptyList());

      List<AppointmentDTO> result = patientService.getAllAppointments(1L);

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // cancelAppointment()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void cancelAppointment_Success() throws InfyHospitalException {
      // Slot far in the future (beyond cutoff)
      timeSlot.setSlotDate(LocalDate.now().plusDays(5));
      timeSlot.setStartTime(LocalTime.of(10, 0));

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByAppointmentId(1L)).thenReturn(Optional.empty());
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));

      Long id = patientService.cancelAppointment(1L);

      assertEquals(1L, id);
      assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
      assertFalse(timeSlot.getBooked());
  }

  @Test
  void cancelAppointment_AppointmentNotFound_ThrowsException() {
      when(appointmentRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.cancelAppointment(99L));
      assertEquals("Service.APPOINTMENT_NOT_FOUND", ex.getMessage());
  }

  @Test
  void cancelAppointment_TokenAlreadyGenerated_ThrowsException() {
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByAppointmentId(1L)).thenReturn(Optional.of(token));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.cancelAppointment(1L));
      assertEquals("Service.CANCELLATION_NOT_ALLOWED", ex.getMessage());
  }

  @Test
  void cancelAppointment_AlreadyCancelled_ThrowsException() {
      appointment.setStatus(AppointmentStatus.CANCELLED);
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByAppointmentId(1L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.cancelAppointment(1L));
      assertEquals("Service.ALREADY_CANCELLED", ex.getMessage());
  }

  @Test
  void cancelAppointment_WithinCutoffHours_ThrowsException() {
      // Slot in 1 hour, cutoff is 2 hours
      timeSlot.setSlotDate(LocalDate.now());
      timeSlot.setStartTime(LocalTime.now().plusHours(1));

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(tokenRepository.findByAppointmentId(1L)).thenReturn(Optional.empty());
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.cancelAppointment(1L));
      assertEquals("Service.CANCELLATION_NOT_ALLOWED", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // reschedule()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void reschedule_Success() throws InfyHospitalException {
      timeSlot.setSlotDate(LocalDate.now().plusDays(5));
      timeSlot.setStartTime(LocalTime.of(10, 0));

      TimeSlot newSlot = new TimeSlot();
      newSlot.setId(2L);
      newSlot.setBooked(false);
      newSlot.setSlotDate(LocalDate.now().plusDays(6));
      newSlot.setStartTime(LocalTime.of(11, 0));

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      when(timeSlotRepository.findById(2L)).thenReturn(Optional.of(newSlot));
      when(appointmentRepository.save(any())).thenReturn(appointment);

      assertDoesNotThrow(() -> patientService.reschedule(1L, 2L));
      assertFalse(timeSlot.getBooked());
      assertTrue(newSlot.getBooked());
  }

  @Test
  void reschedule_WithinCutoff_ThrowsException() {
      timeSlot.setSlotDate(LocalDate.now());
      timeSlot.setStartTime(LocalTime.now().plusMinutes(30));

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.reschedule(1L, 2L));
      assertEquals("Service.RESCHEDULE_NOT_ALLOWED", ex.getMessage());
  }

  @Test
  void reschedule_NewSlotAlreadyBooked_ThrowsException() {
      timeSlot.setSlotDate(LocalDate.now().plusDays(5));
      timeSlot.setStartTime(LocalTime.of(10, 0));

      TimeSlot newSlot = new TimeSlot();
      newSlot.setBooked(true);

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      when(timeSlotRepository.findById(2L)).thenReturn(Optional.of(newSlot));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.reschedule(1L, 2L));
      assertEquals("Service.ALREADY_BOOKED", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getFilteredHistory()
  // ─────────────────────────────────────────────────────────────────────────

//   @Test
//   void getFilteredHistory_NoFilters_ReturnsAllCompleted() throws InfyHospitalException {
//       appointment.setStatus(AppointmentStatus.COMPLETED);
//       when(appointmentRepository.findByPatientIdAndStatus(1L, AppointmentStatus.COMPLETED))
//               .thenReturn(List.of(appointment));
//
//       List<AppointmentDTO> result = patientService.getFilteredHistory(1L, null, null, null);
//
//       assertFalse(result.isEmpty());
//   }

//   @Test
//   void getFilteredHistory_FilterByDoctor() throws InfyHospitalException {
//       appointment.setStatus(AppointmentStatus.COMPLETED);
//       when(appointmentRepository.findByPatientIdAndStatus(1L, AppointmentStatus.COMPLETED))
//               .thenReturn(List.of(appointment));
//
//       List<AppointmentDTO> result = patientService.getFilteredHistory(1L, null, null, 1L);
//
//       assertFalse(result.isEmpty());
//   }

//   @Test
//   void getFilteredHistory_FilterByDoctorNoMatch_ReturnsEmpty() throws InfyHospitalException {
//       appointment.setStatus(AppointmentStatus.COMPLETED);
//       when(appointmentRepository.findByPatientIdAndStatus(1L, AppointmentStatus.COMPLETED))
//               .thenReturn(List.of(appointment));
//
//       List<AppointmentDTO> result = patientService.getFilteredHistory(1L, null, null, 999L);
//
//       assertTrue(result.isEmpty());
//   }

//   @Test
//   void getFilteredHistory_StartDateFilter_ExcludesBefore() throws InfyHospitalException {
//       appointment.setStatus(AppointmentStatus.COMPLETED);
//       timeSlot.setSlotDate(LocalDate.now().minusDays(10));
//       when(appointmentRepository.findByPatientIdAndStatus(1L, AppointmentStatus.COMPLETED))
//               .thenReturn(List.of(appointment));
//
//       List<AppointmentDTO> result = patientService.getFilteredHistory(
//               1L, LocalDate.now().minusDays(3), null, null);
//
//       assertTrue(result.isEmpty());
//   }

//   @Test
//   void getFilteredHistory_EndDateFilter_ExcludesAfter() throws InfyHospitalException {
//       appointment.setStatus(AppointmentStatus.COMPLETED);
//       timeSlot.setSlotDate(LocalDate.now().plusDays(10));
//       when(appointmentRepository.findByPatientIdAndStatus(1L, AppointmentStatus.COMPLETED))
//               .thenReturn(List.of(appointment));
//
//       List<AppointmentDTO> result = patientService.getFilteredHistory(
//               1L, null, LocalDate.now(), null);
//
//       assertTrue(result.isEmpty());
//   }

  // ─────────────────────────────────────────────────────────────────────────
  // getBookingRules()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getBookingRules_Success() throws InfyHospitalException {
      when(adminRepository.getBookingRules()).thenReturn(admin);

      AdminDTO result = patientService.getBookingRules();

      assertNotNull(result);
  }

  @Test
  void getBookingRules_NoAdmin_ThrowsException() {
      when(adminRepository.getBookingRules()).thenReturn(null);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getBookingRules());
      assertEquals("Service.NO_ADMIN_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getPatientPrescription()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getPatientPrescription_Success() throws InfyHospitalException {
      Prescription prescription = new Prescription();
      prescription.setId(1L);
      prescription.setAppointment(appointment);

      when(prescriptionRepository.findByPatientIdAndAppointmentId(1L, 1L))
              .thenReturn(Optional.of(prescription));

      PrescriptionDTO result = patientService.getPatientPrescription(1L, 1L);

      assertNotNull(result);
  }

  @Test
  void getPatientPrescription_NotFound_ThrowsException() {
      when(prescriptionRepository.findByPatientIdAndAppointmentId(1L, 99L))
              .thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getPatientPrescription(1L, 99L));
      assertEquals("Service.Service.PRESCRIPTION_NOT_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getQueuePosition()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getQueuePosition_Success() throws InfyHospitalException {
      DoctorSchedule schedule = new DoctorSchedule();
      schedule.setSlotDuration(15);

      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(tokenRepository.findByPatientIdAndDate(1L, LocalDate.now())).thenReturn(List.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);

      QueuePositionDTO result = patientService.getQueuePosition(1L);

      assertNotNull(result);
      assertEquals("Jane Doe", result.getName());
  }

  @Test
  void getQueuePosition_PatientNotFound_ThrowsException() {
      when(patientRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getQueuePosition(99L));
      assertEquals("Service.NO_PATIENT_FOUND", ex.getMessage());
  }

  @Test
  void getQueuePosition_NoTokenToday_ThrowsException() {
      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(tokenRepository.findByPatientIdAndDate(1L, LocalDate.now()))
              .thenReturn(Collections.emptyList());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getQueuePosition(1L));
      assertEquals("Service.NO_ACTIVE_TOKEN_FOUND", ex.getMessage());
  }

  @Test
  void getQueuePositionByPhone_Success() throws InfyHospitalException {
      DoctorSchedule schedule = new DoctorSchedule();
      schedule.setSlotDuration(15);

      when(patientRepository.findByPhone("9876543210")).thenReturn(Optional.of(patient));
      when(tokenRepository.findByPatientIdAndDate(1L, LocalDate.now())).thenReturn(List.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);

      QueuePositionDTO result = patientService.getQueuePositionByPhone("9876543210");

      assertNotNull(result);
  }

  @Test
  void getQueuePositionByPhone_PatientNotFound_ThrowsException() {
      when(patientRepository.findByPhone("1234567890")).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> patientService.getQueuePositionByPhone("1234567890"));
      assertEquals("Service.NO_PATIENT_FOUND", ex.getMessage());
  }

  @Test
  void getQueuePosition_DoctorPaused_AddsCurrentPauseToWait() throws InfyHospitalException {
      doctor.setPaused(true);
      doctor.setPausedAt(LocalDateTime.now().minusMinutes(10));

      DoctorSchedule schedule = new DoctorSchedule();
      schedule.setSlotDuration(15);

      when(patientRepository.findById(1L)).thenReturn(Optional.of(patient));
      when(tokenRepository.findByPatientIdAndDate(1L, LocalDate.now())).thenReturn(List.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);

      QueuePositionDTO result = patientService.getQueuePosition(1L);

      // estimated wait should include ~10 mins of current pause
      assertTrue(result.getEstimatedWaitTime() >= 10);
  }
}