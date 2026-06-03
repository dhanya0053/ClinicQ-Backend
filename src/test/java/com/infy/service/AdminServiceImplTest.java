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

/**
* Unit tests for AdminServiceImpl.
*
* Root causes of previous failures
* ─────────────────────────────────
* addDoctor / configureDoctorSchedule / updateBookingRules all internally call
* generateTimeSlots(doctorId, daysAhead), which itself calls:
*   1. doctorRepository.findById(doctorId)          → must be stubbed
*   2. doctorScheduleRepository.findByDoctor(doctor) → must be stubbed
*   3. timeSlotRepository.findLatestSlotDate(doctor) → must be stubbed
*   4. timeSlotRepository.existsByDoctorAndSlotDateAndStartTime(...) → stubbed when needed
*
* Every test that exercises a code path reaching generateTimeSlots now stubs
* all four of those calls before calling the method under test.
*/
@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

  @InjectMocks
  private AdminServiceImpl adminService;

  @Mock private DoctorRepository          doctorRepository;
  @Mock private DoctorScheduleRepository  doctorScheduleRepository;
  @Mock private TimeSlotRepository        timeSlotRepository;
  @Mock private AdminRepository           adminRepository;
  @Mock private UserRepository            userRepository;
  @Mock private PasswordEncoder           passwordEncoder;
  @Mock private AppointmentRepository     appointmentRepository;
  @Mock private TokenRepository           tokenRepository;

  private Doctor doctor;
  private User   doctorUser;
  private Admin  admin;

  // ── shared helpers ────────────────────────────────────────────────────────

  @BeforeEach
  void setUp() {
      doctorUser = new User();
      doctorUser.setId(10L);
      doctorUser.setEmail("doc@clinic.com");

      doctor = new Doctor();
      doctor.setId(1L);
      doctor.setName("Dr. Smith");
      doctor.setDepartment(Department.CARDIOLOGY);
      doctor.setUser(doctorUser);

      admin = new Admin();
      admin.setMaxDaysInAdvance(7);
      admin.setMaxPatientsPerSlot(10);
      admin.setCancellationCutoffHours(2);
  }

  /**
   * Stubs every repository call that generateTimeSlots() needs so it
   * completes without error and without saving any slots (all slots "exist").
   *
   * Call this in every test whose code path eventually reaches
   * generateTimeSlots, BEFORE calling the method under test.
   */
  private void stubGenerateTimeSlotsNoop(Doctor d) {
      // generateTimeSlots calls doctorRepository.findById internally
      lenient().when(doctorRepository.findById(d.getId())).thenReturn(Optional.of(d));
      // it calls doctorScheduleRepository.findByDoctor
      lenient().when(doctorScheduleRepository.findByDoctor(d)).thenReturn(Collections.emptyList());
      // it calls timeSlotRepository.findLatestSlotDate
      lenient().when(timeSlotRepository.findLatestSlotDate(d)).thenReturn(null);
      // existsByDoctorAndSlotDateAndStartTime is only reached when schedules are non-empty,
      // so we don't need it here.
  }

  /**
   * Stubs generateTimeSlots so it finds one schedule day and treats every
   * slot as already existing (so saveAll is NOT called). Useful when you
   * want to assert saveAll is called 0 times.
   */
//   private void stubGenerateTimeSlotsWithScheduleAllExist(Doctor d, DoctorSchedule schedule) {
//       lenient().when(doctorRepository.findById(d.getId())).thenReturn(Optional.of(d));
//       lenient().when(doctorScheduleRepository.findByDoctor(d)).thenReturn(List.of(schedule));
//       lenient().when(timeSlotRepository.findLatestSlotDate(d)).thenReturn(null);
//       lenient().when(timeSlotRepository.existsByDoctorAndSlotDateAndStartTime(eq(d), any(), any()))
//                .thenReturn(true);   // all slots already exist → saveAll never called
//   }

  // =========================================================================
  // getAllDoctorSchedules()
  // =========================================================================

  @Test
  void getAllDoctorSchedules_Success_ReturnsMappedDTOs() throws InfyHospitalException {
      DoctorSchedule schedule = buildSchedule(doctor, DayOfWeek.MONDAY);
      when(doctorScheduleRepository.findAll()).thenReturn(List.of(schedule));

      List<DoctorScheduleDTO> result = adminService.getAllDoctorSchedules();

      assertFalse(result.isEmpty());
      assertEquals(1, result.size());
      assertNotNull(result.get(0).getDoctor());
      assertEquals("doc@clinic.com", result.get(0).getDoctor().getUser().getEmail());
      assertEquals(DayOfWeek.MONDAY, result.get(0).getDayOfWeek());
  }

  @Test
  void getAllDoctorSchedules_NoSchedules_ReturnsEmptyList() throws InfyHospitalException {
      when(doctorScheduleRepository.findAll()).thenReturn(Collections.emptyList());

      List<DoctorScheduleDTO> result = adminService.getAllDoctorSchedules();

      assertTrue(result.isEmpty());
  }

  @Test
  void getAllDoctorSchedules_MultipleSchedules_MapsAllCorrectly() throws InfyHospitalException {
      DoctorSchedule s1 = buildSchedule(doctor, DayOfWeek.MONDAY);
      DoctorSchedule s2 = buildSchedule(doctor, DayOfWeek.WEDNESDAY);
      when(doctorScheduleRepository.findAll()).thenReturn(List.of(s1, s2));

      List<DoctorScheduleDTO> result = adminService.getAllDoctorSchedules();

      assertEquals(2, result.size());
  }

  // =========================================================================
  // addDoctor()
  // =========================================================================

  @Test
  void addDoctor_Success_SingleDay() throws InfyHospitalException {
      // Stubs for user/doctor creation
      when(passwordEncoder.encode("pass")).thenReturn("encoded");
      when(userRepository.save(any(User.class))).thenReturn(doctorUser);
      when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);
      // Stubs for the admin lookup that fetches daysAhead
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      // Stubs for the inner generateTimeSlots call (no-op: empty schedule list)
      stubGenerateTimeSlotsNoop(doctor);

      Long id = adminService.addDoctor(
              "doc@clinic.com", "pass", "Dr. Smith",
              Department.CARDIOLOGY, Gender.MALE, "9876543210",
              "Room 1", "Cardiologist",
              List.of(DayOfWeek.MONDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      assertEquals(1L, id);
      // One schedule row saved for the one day
      verify(doctorScheduleRepository, times(1)).save(any(DoctorSchedule.class));
  }

  @Test
  void addDoctor_MultipleScheduleDays_SavesOneRowPerDay() throws InfyHospitalException {
      when(passwordEncoder.encode(anyString())).thenReturn("encoded");
      when(userRepository.save(any(User.class))).thenReturn(doctorUser);
      when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.addDoctor(
              "doc@clinic.com", "pass", "Dr. Smith",
              Department.CARDIOLOGY, Gender.MALE, "9876543210",
              "Room 1", "Desc",
              List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      // Three days → three DoctorSchedule rows
      verify(doctorScheduleRepository, times(3)).save(any(DoctorSchedule.class));
  }

  @Test
  void addDoctor_PasswordIsEncoded() throws InfyHospitalException {
      when(passwordEncoder.encode("rawPass")).thenReturn("bcryptHash");
      when(userRepository.save(any(User.class))).thenReturn(doctorUser);
      when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.addDoctor(
              "doc@clinic.com", "rawPass", "Dr. Smith",
              Department.CARDIOLOGY, Gender.MALE, "9876543210",
              "Room 1", "Desc",
              List.of(DayOfWeek.MONDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      // Verify password encoder was called with the raw password
      verify(passwordEncoder).encode("rawPass");
      // Verify the saved user has the encoded password
      ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
      verify(userRepository).save(userCaptor.capture());
      assertEquals("bcryptHash", userCaptor.getValue().getPassword());
  }

  @Test
  void addDoctor_UserCreatedWithDoctorRole() throws InfyHospitalException {
      when(passwordEncoder.encode(anyString())).thenReturn("encoded");
      when(userRepository.save(any(User.class))).thenReturn(doctorUser);
      when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.addDoctor(
              "doc@clinic.com", "pass", "Dr. Smith",
              Department.CARDIOLOGY, Gender.MALE, "9876543210",
              "Room 1", "Desc",
              List.of(DayOfWeek.MONDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
      verify(userRepository).save(userCaptor.capture());
      assertEquals(Role.DOCTOR, userCaptor.getValue().getRole());
  }

  @Test
  void addDoctor_GeneratesTimeSlotsAfterSave() throws InfyHospitalException {
      when(passwordEncoder.encode(anyString())).thenReturn("encoded");
      when(userRepository.save(any(User.class))).thenReturn(doctorUser);
      when(doctorRepository.save(any(Doctor.class))).thenReturn(doctor);
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.addDoctor(
              "doc@clinic.com", "pass", "Dr. Smith",
              Department.CARDIOLOGY, Gender.MALE, "9876543210",
              "Room 1", "Desc",
              List.of(DayOfWeek.MONDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      // generateTimeSlots calls doctorRepository.findById internally
      // We verify it was reached (called at least for the internal lookup)
      verify(doctorRepository, atLeastOnce()).findById(1L);
  }

  // =========================================================================
  // deleteDoctor()
  // =========================================================================

  @Test
  void deleteDoctor_Success_DeletesAllRelatedEntities() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));

      adminService.deleteDoctor(1L);

      verify(tokenRepository).deleteByDoctorId(1L);
      verify(appointmentRepository).deleteByDoctorId(1L);
      verify(timeSlotRepository).deleteByDoctor(doctor);
      verify(doctorScheduleRepository).deleteByDoctorId(1L);
      verify(doctorRepository).delete(doctor);
      verify(userRepository).deleteById(doctorUser.getId());
  }

  @Test
  void deleteDoctor_NotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> adminService.deleteDoctor(99L));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
      // Nothing should be deleted when doctor not found
      verify(doctorRepository, never()).delete(any());
      verify(userRepository, never()).deleteById(any());
  }

  @Test
  void deleteDoctor_DeletesInCorrectOrder() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      InOrder inOrder = inOrder(
              tokenRepository, appointmentRepository, timeSlotRepository,
              doctorScheduleRepository, doctorRepository, userRepository);

      adminService.deleteDoctor(1L);

      inOrder.verify(tokenRepository).deleteByDoctorId(1L);
      inOrder.verify(appointmentRepository).deleteByDoctorId(1L);
      inOrder.verify(timeSlotRepository).deleteByDoctor(doctor);
      inOrder.verify(doctorScheduleRepository).deleteByDoctorId(1L);
      inOrder.verify(doctorRepository).delete(doctor);
      inOrder.verify(userRepository).deleteById(doctorUser.getId());
  }

  // =========================================================================
  // configureDoctorSchedule()
  // =========================================================================

  @Test
  void configureDoctorSchedule_Success_ClearsOldAndSavesNew() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      // Stub the inner generateTimeSlots (no-op)
      stubGenerateTimeSlotsNoop(doctor);

      adminService.configureDoctorSchedule(
              1L,
              List.of(DayOfWeek.TUESDAY),
              LocalTime.of(10, 0), LocalTime.of(16, 0), 20);

      // Old schedules deleted
      verify(doctorScheduleRepository).deleteByDoctorId(1L);
      // Old unbooked slots deleted
      verify(timeSlotRepository).deleteFutureUnbookedSlots(eq(1L), any(LocalDate.class));
      // New schedule saved for TUESDAY
      verify(doctorScheduleRepository).save(any(DoctorSchedule.class));
  }

  @Test
  void configureDoctorSchedule_MultipleDays_SavesOneRowPerDay() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.configureDoctorSchedule(
              1L,
              List.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
              LocalTime.of(9, 0), LocalTime.of(17, 0), 15);

      verify(doctorScheduleRepository, times(2)).save(any(DoctorSchedule.class));
  }

  @Test
  void configureDoctorSchedule_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> adminService.configureDoctorSchedule(
                      99L, List.of(DayOfWeek.MONDAY),
                      LocalTime.of(9, 0), LocalTime.of(17, 0), 15));

      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
      verify(doctorScheduleRepository, never()).deleteByDoctorId(any());
      verify(doctorScheduleRepository, never()).save(any());
  }

  @Test
  void configureDoctorSchedule_AdminNotFound_ThrowsException() {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> adminService.configureDoctorSchedule(
                      1L, List.of(DayOfWeek.MONDAY),
                      LocalTime.of(9, 0), LocalTime.of(17, 0), 15));

      assertEquals("Service.NO_ADMIN_FOUND", ex.getMessage());
  }

  // =========================================================================
  // generateTimeSlots()
  // =========================================================================

  @Test
  void generateTimeSlots_DoctorNotFound_ThrowsException() {
      when(doctorRepository.findById(99L)).thenReturn(Optional.empty());

      InfyHospitalException ex = assertThrows(InfyHospitalException.class,
              () -> adminService.generateTimeSlots(99L, 7));
      assertEquals("Service.NO_DOCTOR_FOUND", ex.getMessage());
  }

  @Test
  void generateTimeSlots_NoSchedules_SavesNoSlots() throws InfyHospitalException {
      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctor(doctor)).thenReturn(Collections.emptyList());
      when(timeSlotRepository.findLatestSlotDate(doctor)).thenReturn(null);

      adminService.generateTimeSlots(1L, 7);

      verify(timeSlotRepository, never()).saveAll(any());
  }

  @Test
  void generateTimeSlots_NewGeneration_BulkSavesSlots() throws InfyHospitalException {
      // Schedule for today's day of week so at least one slot falls in the window
      DoctorSchedule schedule = buildSchedule(doctor, LocalDate.now().getDayOfWeek());

      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctor(doctor)).thenReturn(List.of(schedule));
      when(timeSlotRepository.findLatestSlotDate(doctor)).thenReturn(null);
      // Slots don't exist yet → they should be created
      when(timeSlotRepository.existsByDoctorAndSlotDateAndStartTime(eq(doctor), any(), any()))
              .thenReturn(false);

      adminService.generateTimeSlots(1L, 1);

      verify(timeSlotRepository).saveAll(argThat(slots -> {
          List<TimeSlot> list = new ArrayList<>();
          slots.forEach(list::add);
          return !list.isEmpty();
      }));
  }

  @Test
  void generateTimeSlots_AllSlotsAlreadyExist_SavesNothing() throws InfyHospitalException {
      DoctorSchedule schedule = buildSchedule(doctor, LocalDate.now().getDayOfWeek());

      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctor(doctor)).thenReturn(List.of(schedule));
      when(timeSlotRepository.findLatestSlotDate(doctor)).thenReturn(null);
      // All slots already exist
      when(timeSlotRepository.existsByDoctorAndSlotDateAndStartTime(eq(doctor), any(), any()))
              .thenReturn(true);

      adminService.generateTimeSlots(1L, 1);

      verify(timeSlotRepository, never()).saveAll(any());
  }

  @Test
  void generateTimeSlots_StartsFromDayAfterLatestSlot() throws InfyHospitalException {
      LocalDate latestSlotDate = LocalDate.now().plusDays(3);

      when(doctorRepository.findById(1L)).thenReturn(Optional.of(doctor));
      when(doctorScheduleRepository.findByDoctor(doctor)).thenReturn(Collections.emptyList());
      when(timeSlotRepository.findLatestSlotDate(doctor)).thenReturn(latestSlotDate);

      // daysAhead=3 → endDate = today+3 = latestSlotDate → startDate = today+4 > endDate
      // So the while loop body never executes and saveAll is never called
      adminService.generateTimeSlots(1L, 3);

      verify(timeSlotRepository, never()).saveAll(any());
  }

  // =========================================================================
  // updateBookingRules()
  // =========================================================================

  @Test
  void updateBookingRules_Success_UpdatesAdminEntity() throws InfyHospitalException {
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      // No doctors → loop body never runs → no generateTimeSlots call
      when(doctorRepository.findAll()).thenReturn(Collections.emptyList());

      adminService.updateBookingRules(5, 14, 3);

      assertEquals(14, admin.getMaxDaysInAdvance());
      assertEquals(5, admin.getMaxPatientsPerSlot());
      assertEquals(3, admin.getCancellationCutoffHours());
      verify(adminRepository).save(admin);
  }

  @Test
  void updateBookingRules_WithDoctors_DeletesFutureSlotsAndRegenerates()
          throws InfyHospitalException {
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      when(doctorRepository.findAll()).thenReturn(List.of(doctor));
      stubGenerateTimeSlotsNoop(doctor);

      adminService.updateBookingRules(10, 7, 2);

      // Must trim future unbooked slots beyond the new window
      verify(timeSlotRepository).deleteFutureUnbookedSlots(eq(doctor.getId()), any(LocalDate.class));
      // Must call generateTimeSlots (internally calls doctorRepository.findById)
      verify(doctorRepository, atLeastOnce()).findById(doctor.getId());
  }

  @Test
  void updateBookingRules_NoExistingAdmin_CreatesNewAdminEntity() throws InfyHospitalException {
      // findTopByOrderByIdAsc returns empty → orElse(new Admin()) is used
      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());
      when(doctorRepository.findAll()).thenReturn(Collections.emptyList());

      assertDoesNotThrow(() -> adminService.updateBookingRules(5, 10, 2));

      verify(adminRepository).save(any(Admin.class));
  }

  @Test
  void updateBookingRules_MultipleDoctors_ProcessesEach() throws InfyHospitalException {
      Doctor doctor2 = new Doctor();
      doctor2.setId(2L);
      doctor2.setName("Dr. Jones");
      doctor2.setDepartment(Department.ORTHOPEDICS);
      User u2 = new User(); u2.setId(20L); u2.setEmail("jones@clinic.com");
      doctor2.setUser(u2);

      when(adminRepository.findTopByOrderByIdAsc()).thenReturn(Optional.of(admin));
      when(doctorRepository.findAll()).thenReturn(List.of(doctor, doctor2));
      stubGenerateTimeSlotsNoop(doctor);
      stubGenerateTimeSlotsNoop(doctor2);

      adminService.updateBookingRules(10, 7, 2);

      // deleteFutureUnbookedSlots should be called for each doctor
      verify(timeSlotRepository).deleteFutureUnbookedSlots(eq(doctor.getId()), any());
      verify(timeSlotRepository).deleteFutureUnbookedSlots(eq(doctor2.getId()), any());
  }

  // =========================================================================
  // getSummary()
  // =========================================================================

  @Test
  void getSummary_Success_ReturnsAllCounts() throws InfyHospitalException {
      LocalDate start = LocalDate.now().minusDays(7);
      LocalDate end   = LocalDate.now();

      when(appointmentRepository.getTotalAppointments(1L, start, end)).thenReturn(50L);
      when(appointmentRepository.getWalkInCount(1L, AppointmentType.WALK_IN, start, end)).thenReturn(10L);
      when(appointmentRepository.countByAppointmentStatus(1L, AppointmentStatus.COMPLETED, start, end)).thenReturn(35L);
      when(appointmentRepository.countByAppointmentStatus(1L, AppointmentStatus.NO_SHOW, start, end)).thenReturn(5L);

      AdminStatsSummaryDTO result = adminService.getSummary(1L, start, end);

      assertEquals(50L, result.getTotalAppointments());
      assertEquals(10L, result.getTotalWalkIns());
      assertEquals(35L, result.getTotalCompleted());
      assertEquals(5L,  result.getTotalNoShows());
  }

  @Test
  void getSummary_ZeroCounts_ReturnsAllZeros() throws InfyHospitalException {
      LocalDate start = LocalDate.now().minusDays(1);
      LocalDate end   = LocalDate.now();

      when(appointmentRepository.getTotalAppointments(anyLong(), any(), any())).thenReturn(0L);
      when(appointmentRepository.getWalkInCount(anyLong(), any(), any(), any())).thenReturn(0L);
      when(appointmentRepository.countByAppointmentStatus(anyLong(), eq(AppointmentStatus.COMPLETED), any(), any())).thenReturn(0L);
      when(appointmentRepository.countByAppointmentStatus(anyLong(), eq(AppointmentStatus.NO_SHOW), any(), any())).thenReturn(0L);

      AdminStatsSummaryDTO result = adminService.getSummary(1L, start, end);

      assertEquals(0L, result.getTotalAppointments());
      assertEquals(0L, result.getTotalWalkIns());
      assertEquals(0L, result.getTotalCompleted());
      assertEquals(0L, result.getTotalNoShows());
  }

  @Test
  void getSummary_WalkInsEqualTotal_WhenAllAreWalkIns() throws InfyHospitalException {
      LocalDate start = LocalDate.now().minusDays(3);
      LocalDate end   = LocalDate.now();

      when(appointmentRepository.getTotalAppointments(anyLong(), any(), any())).thenReturn(20L);
      when(appointmentRepository.getWalkInCount(anyLong(), any(), any(), any())).thenReturn(20L);
      when(appointmentRepository.countByAppointmentStatus(anyLong(), any(), any(), any())).thenReturn(0L);

      AdminStatsSummaryDTO result = adminService.getSummary(1L, start, end);

      assertEquals(result.getTotalAppointments(), result.getTotalWalkIns());
  }

  // =========================================================================
  // getChartData()
  // =========================================================================

  @Test
  void getChartData_Success_ReturnsMappedDTOs() throws InfyHospitalException {
      LocalDate start = LocalDate.now().minusDays(3);
      LocalDate end   = LocalDate.now();

      Object[] row1 = {LocalDate.now().minusDays(2), 10L};
      Object[] row2 = {LocalDate.now().minusDays(1), 15L};
      Object[] row3 = {LocalDate.now(),               8L};

      when(appointmentRepository.getDailyPatientCounts(1L, start, end))
              .thenReturn(List.of(row1, row2, row3));

      List<DailyPatientCountDTO> result = adminService.getChartData(start, end, 1L);

      assertEquals(3, result.size());
      assertEquals(LocalDate.now().minusDays(2), result.get(0).getDate());
      assertEquals(10L, result.get(0).getPatientCount());
      assertEquals(15L, result.get(1).getPatientCount());
      assertEquals(8L,  result.get(2).getPatientCount());
  }

  @Test
  void getChartData_NoData_ReturnsEmptyList() throws InfyHospitalException {
      when(appointmentRepository.getDailyPatientCounts(anyLong(), any(), any()))
              .thenReturn(Collections.emptyList());

      List<DailyPatientCountDTO> result = adminService.getChartData(
              LocalDate.now().minusDays(3), LocalDate.now(), 1L);

      assertTrue(result.isEmpty());
  }


  // =========================================================================
  // Private helpers
  // =========================================================================

  private DoctorSchedule buildSchedule(Doctor d, DayOfWeek day) {
      DoctorSchedule s = new DoctorSchedule();
      s.setDoctor(d);
      s.setDayOfWeek(day);
      s.setStartTime(LocalTime.of(9, 0));
      s.setEndTime(LocalTime.of(10, 0));   // 1-hour window
      s.setSlotDuration(30);               // 2 slots per day
      s.setCreatedAt(LocalDateTime.now());
      return s;
  }
}
