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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceptionistServiceImplTest {

  @InjectMocks
  private ReceptionistServiceImpl receptionistService;

  @Mock private PatientRepository patientRepository;
  @Mock private TokenRepository tokenRepository;
  @Mock private DoctorRepository doctorRepository;
  @Mock private AppointmentRepository appointmentRepository;
  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private DoctorScheduleRepository doctorScheduleRepository;

  private Doctor doctor;
  private Patient patient;
  private Appointment appointment;
  private Token token;
  private DoctorSchedule schedule;
  private PatientDTO patientDTO;

  @BeforeEach
  void setUp() {
      User user = new User();
      user.setEmail("doc@clinic.com");

      doctor = new Doctor();
      doctor.setId(1L);
      doctor.setName("Dr. Smith");
      doctor.setDepartment(Department.CARDIOLOGY);
      doctor.setUser(user);

      patient = new Patient();
      patient.setId(1L);
      patient.setName("Jane Doe");
      patient.setPhone("9876543210");

      appointment = new Appointment();
      appointment.setId(1L);
      appointment.setPatient(patient);
      appointment.setDoctor(doctor);
      appointment.setStatus(AppointmentStatus.BOOKED);

      TimeSlot timeSlot = new TimeSlot();
      timeSlot.setSlotDate(LocalDate.now());
      timeSlot.setStartTime(LocalTime.of(10, 0));
      appointment.setTimeSlot(timeSlot);

      token = new Token();
      token.setId(1L);
      token.setDoctor(doctor);
      token.setPatient(patient);
      token.setStatus(TokenStatus.WAITING);
      token.setPosition(1);
      token.setAppointment(appointment);

      schedule = new DoctorSchedule();
      schedule.setDayOfWeek(LocalDate.now().getDayOfWeek());
      schedule.setStartTime(LocalTime.MIN);
      schedule.setEndTime(LocalTime.MAX);
      schedule.setSlotDuration(15);

      UserDTO userDTO = new UserDTO();
      userDTO.setEmail("patient@example.com");
      userDTO.setPassword("pass1234");

      patientDTO = new PatientDTO();
      patientDTO.setName("John Walk");
      patientDTO.setPhone("9876543210");
      patientDTO.setDateOfBirth(LocalDate.of(1990, 5, 15));
      patientDTO.setGender(Gender.MALE);
      patientDTO.setUser(userDTO);
  }

  // ─────────────────────────────────────────────────────────────────────────
  // registerWalkIn()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void registerWalkIn_Success_NewPatient() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);
      when(userRepository.findByEmail("patient@example.com")).thenReturn(Optional.empty());
      when(passwordEncoder.encode(anyString())).thenReturn("encodedPass");
      User savedUser = new User();
      savedUser.setEmail("patient@example.com");
      when(userRepository.save(any())).thenReturn(savedUser);
      when(patientRepository.findByPhone("9876543210")).thenReturn(Optional.empty());
      when(patientRepository.save(any())).thenReturn(patient);
      when(tokenRepository.findTopByDoctorIdAndDateOrderByTokenNumberDesc(anyLong(), any()))
              .thenReturn(null);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());
      when(appointmentRepository.save(any())).thenReturn(appointment);
      when(tokenRepository.save(any())).thenReturn(token);

      TokenDTO result = receptionistService.registerWalkIn(patientDTO, 1L);

      assertNotNull(result);
  }

  @Test
  void registerWalkIn_ExistingPatient_ReuseRecord() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);
      when(userRepository.findByEmail("patient@example.com"))
              .thenReturn(Optional.of(new User()));
      when(patientRepository.findByPhone("9876543210")).thenReturn(Optional.of(patient));
      when(tokenRepository.findTopByDoctorIdAndDateOrderByTokenNumberDesc(anyLong(), any()))
              .thenReturn(null);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());
      when(appointmentRepository.save(any())).thenReturn(appointment);
      when(tokenRepository.save(any())).thenReturn(token);

      TokenDTO result = receptionistService.registerWalkIn(patientDTO, 1L);

      assertNotNull(result);
      verify(patientRepository, never()).save(any());
  }

  @Test
  void registerWalkIn_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.registerWalkIn(patientDTO, 99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void registerWalkIn_DoctorNotScheduledToday_ThrowsException() {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(null);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.registerWalkIn(patientDTO, 1L));
      assertEquals("Service.DOCTOR_NOT_AVAILABLE_TODAY", ex.getMessage());
  }

  @Test
  void registerWalkIn_OutsideDoctorHours_ThrowsException() {
      schedule.setStartTime(LocalTime.of(22, 0));
      schedule.setEndTime(LocalTime.of(23, 59));
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.registerWalkIn(patientDTO, 1L));
      assertEquals("Service.DOCTOR_NOT_AVAILABLE_NOW", ex.getMessage());
  }

  @Test
  void registerWalkIn_NullUserDetails_ThrowsException() {
      patientDTO.setUser(null);
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.registerWalkIn(patientDTO, 1L));
      assertEquals("Service.USER_DETAILS_REQUIRED", ex.getMessage());
  }

  @Test
  void registerWalkIn_TokenNumberIncrementsCorrectly() throws InfyHospitalException {
      Token lastToken = new Token();
      lastToken.setTokenNumber(5);

      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(anyLong(), any()))
              .thenReturn(schedule);
      when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(new User()));
      when(patientRepository.findByPhone(anyString())).thenReturn(Optional.of(patient));
      when(tokenRepository.findTopByDoctorIdAndDateOrderByTokenNumberDesc(anyLong(), any()))
              .thenReturn(lastToken);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());
      when(appointmentRepository.save(any())).thenReturn(appointment);

      ArgumentCaptor<Token> captor = ArgumentCaptor.forClass(Token.class);
      when(tokenRepository.save(captor.capture())).thenReturn(token);

      receptionistService.registerWalkIn(patientDTO, 1L);

      assertEquals(6, captor.getValue().getTokenNumber());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // checkIn()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void checkIn_Success() throws InfyHospitalException {
      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(doctorRepository.findById(anyLong())).thenReturn(Optional.of(doctor));
      when(tokenRepository.findTopByDoctorIdAndDateOrderByTokenNumberDesc(anyLong(), any()))
              .thenReturn(null);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());
      when(tokenRepository.save(any())).thenReturn(token);

      TokenDTO result = receptionistService.checkIn(1L);

      assertNotNull(result);
      assertEquals(AppointmentStatus.CHECKED_IN, appointment.getStatus());
  }

  @Test
  void checkIn_AppointmentNotFound_ThrowsException() {
      when(appointmentRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.checkIn(99L));
      assertEquals("Service.APPOINTMENT_NOT_FOUND", ex.getMessage());
  }

  @Test
  void checkIn_AssignsCorrectPosition() throws InfyHospitalException {
      Token existing = new Token();
      existing.setPosition(3);

      when(appointmentRepository.findById(1L)).thenReturn(Optional.of(appointment));
      when(doctorRepository.findById(anyLong())).thenReturn(Optional.of(doctor));
      when(tokenRepository.findTopByDoctorIdAndDateOrderByTokenNumberDesc(anyLong(), any()))
              .thenReturn(null);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(List.of(existing, new Token()));
      ArgumentCaptor<Token> captor = ArgumentCaptor.forClass(Token.class);
      when(tokenRepository.save(captor.capture())).thenReturn(token);

      receptionistService.checkIn(1L);

      assertEquals(3, captor.getValue().getPosition());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // searchPatient()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void searchPatient_Success() throws InfyHospitalException {
      AppointmentSearchDTO searchDTO = new AppointmentSearchDTO();
      when(appointmentRepository.findByPatientNameOrPhone("Jane"))
              .thenReturn(List.of(searchDTO));

      List<AppointmentSearchDTO> result = receptionistService.searchPatient("Jane");

      assertFalse(result.isEmpty());
  }

  @Test
  void searchPatient_NoResults_ReturnsEmpty() throws InfyHospitalException {
      when(appointmentRepository.findByPatientNameOrPhone("Unknown"))
              .thenReturn(Collections.emptyList());

      List<AppointmentSearchDTO> result = receptionistService.searchPatient("Unknown");

      assertTrue(result.isEmpty());
  }

  @Test
  void searchPatient_NullKeyword_ReturnsEmpty() throws InfyHospitalException {
      List<AppointmentSearchDTO> result = receptionistService.searchPatient(null);

      assertTrue(result.isEmpty());
      verify(appointmentRepository, never()).findByPatientNameOrPhone(any());
  }

  @Test
  void searchPatient_EmptyKeyword_ReturnsEmpty() throws InfyHospitalException {
      List<AppointmentSearchDTO> result = receptionistService.searchPatient("   ");

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getQueue()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getQueue_ReturnsOnlyWaitingTokens() throws InfyHospitalException {
      Token completed = new Token();
      completed.setStatus(TokenStatus.COMPLETED);

      when(tokenRepository.findByDoctorIdAndDateOrderByPositionAsc(1L, LocalDate.now()))
              .thenReturn(List.of(token, completed));

      List<TokenDTO> result = receptionistService.getQueue(1L);

      assertEquals(1, result.size());
  }

  @Test
  void getQueue_EmptyQueue_ReturnsEmptyList() throws InfyHospitalException {
      when(tokenRepository.findByDoctorIdAndDateOrderByPositionAsc(1L, LocalDate.now()))
              .thenReturn(Collections.emptyList());

      List<TokenDTO> result = receptionistService.getQueue(1L);

      assertTrue(result.isEmpty());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getTodaysAppointment()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getTodaysAppointment_Success() throws InfyHospitalException {
      when(appointmentRepository.findByTimeSlot_SlotDate(LocalDate.now()))
              .thenReturn(List.of(appointment));

      List<AppointmentDTO> result = receptionistService.getTodaysAppointment();

      assertFalse(result.isEmpty());
  }

  @Test
  void getTodaysAppointment_ExcludesCancelled() throws InfyHospitalException {
      Appointment cancelled = new Appointment();
      cancelled.setStatus(AppointmentStatus.CANCELLED);
      cancelled.setTimeSlot(appointment.getTimeSlot());

      when(appointmentRepository.findByTimeSlot_SlotDate(LocalDate.now()))
              .thenReturn(List.of(appointment, cancelled));

      List<AppointmentDTO> result = receptionistService.getTodaysAppointment();

      assertEquals(1, result.size());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // markNoShowAppointments()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void markNoShowAppointments_MarksCorrectly() {
      when(appointmentRepository.missedAppointments(any(), any()))
              .thenReturn(List.of(appointment));

      receptionistService.markNoShowAppointments();

      assertEquals(AppointmentStatus.NO_SHOW, appointment.getStatus());
  }

  @Test
  void markNoShowAppointments_NoMissed_DoesNothing() {
      when(appointmentRepository.missedAppointments(any(), any()))
              .thenReturn(Collections.emptyList());

      assertDoesNotThrow(() -> receptionistService.markNoShowAppointments());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // moveToken()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void moveToken_Success() throws InfyHospitalException {
      Doctor newDoctor = new Doctor();
      newDoctor.setId(2L);

      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(eq(2L), any()))
              .thenReturn(schedule);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(eq(1L), any(), any()))
              .thenReturn(new ArrayList<>(List.of(token)));
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(eq(2L), any(), any()))
              .thenReturn(Collections.emptyList());
      when(tokenRepository.save(any())).thenReturn(token);

      TokenDTO result = receptionistService.moveToken(1L, newDoctor);

      assertNotNull(result);
      assertEquals(newDoctor, token.getDoctor());
  }

  @Test
  void moveToken_TokenNotFound_ThrowsException() {
      when(tokenRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.moveToken(99L, new Doctor()));
      assertEquals("Service.NO_TOKEN_FOUND", ex.getMessage());
  }

  @Test
  void moveToken_TokenNotWaiting_ThrowsException() {
      token.setStatus(TokenStatus.IN_CONSULTATION);
      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.moveToken(1L, new Doctor()));
      assertEquals("Service.CANNOT_MOVE", ex.getMessage());
  }

  @Test
  void moveToken_NewDoctorNotScheduledToday_ThrowsException() {
      Doctor newDoctor = new Doctor();
      newDoctor.setId(2L);

      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(eq(2L), any()))
              .thenReturn(null);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.moveToken(1L, newDoctor));
      assertEquals("Service.DOCTOR_NOT_AVAILABLE_TODAY", ex.getMessage());
  }

  @Test
  void moveToken_NewDoctorOutsideHours_ThrowsException() {
      schedule.setStartTime(LocalTime.of(22, 0));
      schedule.setEndTime(LocalTime.of(23, 59));

      Doctor newDoctor = new Doctor();
      newDoctor.setId(2L);

      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(eq(2L), any()))
              .thenReturn(schedule);

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.moveToken(1L, newDoctor));
      assertEquals("Service.DOCTOR_NOT_AVAILABLE_NOW", ex.getMessage());
  }

  @Test
  void moveToken_UpdatesAppointmentDoctor() throws InfyHospitalException {
      Doctor newDoctor = new Doctor();
      newDoctor.setId(2L);
      token.setAppointment(appointment);

      when(tokenRepository.findById(1L)).thenReturn(Optional.of(token));
      when(doctorScheduleRepository.findByDoctorIdAndDayOfWeek(eq(2L), any()))
              .thenReturn(schedule);
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(eq(1L), any(), any()))
              .thenReturn(new ArrayList<>(List.of(token)));
      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(eq(2L), any(), any()))
              .thenReturn(Collections.emptyList());
      when(tokenRepository.save(any())).thenReturn(token);

      receptionistService.moveToken(1L, newDoctor);

      assertEquals(newDoctor, appointment.getDoctor());
      verify(appointmentRepository).save(appointment);
  }

  // ─────────────────────────────────────────────────────────────────────────
  // reorderQueue()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void reorderQueue_Success() throws InfyHospitalException {
      Token t1 = new Token(); t1.setId(1L); t1.setPosition(1);
      Token t2 = new Token(); t2.setId(2L); t2.setPosition(2);

      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(new ArrayList<>(List.of(t1, t2)));

      receptionistService.reorderQueue(1L, List.of(2L, 1L));

      assertEquals(1, t2.getPosition());
      assertEquals(2, t1.getPosition());
  }

  @Test
  void reorderQueue_WrongListSize_ThrowsException() {
      Token t1 = new Token(); t1.setId(1L);
      Token t2 = new Token(); t2.setId(2L);

      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(new ArrayList<>(List.of(t1, t2)));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.reorderQueue(1L, List.of(1L)));
      assertEquals("Service.INVALID_REORDER_LIST", ex.getMessage());
  }

  @Test
  void reorderQueue_UnknownTokenId_ThrowsException() {
      Token t1 = new Token(); t1.setId(1L);

      when(tokenRepository.findByDoctorIdAndDateAndStatusInOrderByPositionAsc(anyLong(), any(), any()))
              .thenReturn(new ArrayList<>(List.of(t1)));

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> receptionistService.reorderQueue(1L, List.of(999L)));
      assertEquals("Service.NO_TOKEN_FOUND", ex.getMessage());
  }

  // ─────────────────────────────────────────────────────────────────────────
  // getAllQueues()
  // ─────────────────────────────────────────────────────────────────────────

  @Test
  void getAllQueues_ReturnsAllWaitingTokens() {
      when(tokenRepository.findByDateAndStatusOrderByDoctorIdAscPositionAsc(any(), eq(TokenStatus.WAITING)))
              .thenReturn(List.of(token));

      List<TokenDTO> result = receptionistService.getAllQueues();

      assertFalse(result.isEmpty());
  }

  @Test
  void getAllQueues_EmptyResult_ReturnsEmptyList() {
      when(tokenRepository.findByDateAndStatusOrderByDoctorIdAscPositionAsc(any(), eq(TokenStatus.WAITING)))
              .thenReturn(Collections.emptyList());

      List<TokenDTO> result = receptionistService.getAllQueues();

      assertTrue(result.isEmpty());
  }
}