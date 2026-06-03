package com.infy.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.infy.entity.Doctor;
import com.infy.entity.Token;
import com.infy.models.TokenStatus;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {

    List<Token> findByDoctorAndCheckInTimeBetweenOrderByPositionAsc(
            Doctor doctor,
            LocalDateTime start,
            LocalDateTime end);

    Token findTopByDoctorIdAndDateOrderByTokenNumberDesc(
            Long doctorId,
            LocalDate now);

    List<Token> findByDoctorIdAndDateOrderByPositionAsc(
            Long doctorId,
            LocalDate date);

    List<Token> findByDoctorIdAndDateAndStatusInOrderByPositionAsc(
            Long doctorId,
            LocalDate date,
            List<TokenStatus> statuses);

    long countByDoctorAndDate(
            Doctor doctor,
            LocalDate date);

    List<Token> findByDateAndStatusOrderByDoctorIdAscPositionAsc(
            LocalDate appointmentDate,
            TokenStatus status);

    void deleteByDoctorId(Long doctorId);

    List<Token> findByDateBefore(LocalDate date);

    @Query("""
            SELECT t FROM Token t
            JOIN FETCH t.doctor d
            WHERE t.date = CURRENT_DATE
            AND (t.status = 'WAITING' OR t.status = 'IN_CONSULTATION')
            ORDER BY d.department, d.id, t.position ASC
            """)
    List<Token> findTodayActiveTokens();

    // Find tokens for a patient checked in after a given timestamp
    @Query("""
            SELECT t FROM Token t
            WHERE t.patient.id = :patientId
            AND t.checkInTime >= :since
            ORDER BY t.checkInTime DESC
            """)
    List<Token> findByPatientIdAndCheckInTimeAfter(
            @Param("patientId") Long patientId,
            @Param("since") LocalDateTime since);

    // Find tokens by patient id and date
    @Query("""
            SELECT t FROM Token t
            WHERE t.patient.id = :patientId
            AND t.date = :date
            ORDER BY t.checkInTime DESC
            """)
    List<Token> findByPatientIdAndDate(
            @Param("patientId") Long patientId,
            @Param("date") LocalDate date);

    // Find tokens by patient phone and date
    @Query("""
            SELECT t FROM Token t
            WHERE t.patient.phone = :phone
            AND t.date = :date
            ORDER BY t.checkInTime DESC
            """)
    List<Token> findByPatientPhoneAndDate(
            @Param("phone") String phone,
            @Param("date") LocalDate date);

    Optional<Token> findByAppointmentId(Long appointmentId);

    Token findFirstByPatientIdAndDate(
            Long patientId,
            LocalDate date);

    List<Token> findByDoctorIdAndDateOrderByPosition(
            Long doctorId,
            LocalDate date);

    Token findFirstByDoctorIdAndStatus(
            Long doctorId,
            String status);

    List<Token> findFirstByPatientIdAndStatus(
            Long patientId,
            String status);
}