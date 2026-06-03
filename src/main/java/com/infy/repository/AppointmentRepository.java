//package com.infy.repository;
//
//import com.infy.dto.AppointmentSearchDTO;
//import com.infy.entity.Appointment;
//import com.infy.models.AppointmentStatus;
//import com.infy.models.AppointmentType;
//import java.time.LocalDate;
//import java.time.LocalTime;
//import java.util.List;
//import java.util.Optional;
//import org.springframework.data.jpa.repository.JpaRepository;
//import org.springframework.data.jpa.repository.Query;
//import org.springframework.data.repository.query.Param;
//
//public interface AppointmentRepository
//    extends JpaRepository<Appointment, Long> {
//     
//    List<Appointment> findByPatientId(Long patientId);
//     
//    List<Appointment> findByDoctorId(Long doctorId);
//     
//    List<Appointment> findByStatus(AppointmentStatus status);
//     
//    Optional<Appointment> findByTimeSlotId(Long timeSlotId);
//
//             List<Appointment> findByPatientIdAndStatus(
//            Long patientId,
//             AppointmentStatus status);
//     
//    List<Appointment> findByTimeSlot_SlotDate(LocalDate slotDate);
//
//    @Query("""
//            SELECT a FROM Appointment a
//            WHERE a.status = 'BOOKED'
//            AND (a.timeSlot.slotDate<:currentDate OR
//                (a.timeSlot.slotDate=:currentDate AND a.timeSlot.startTime<:currentTime))""")    
//    List<Appointment> missedAppointments(@Param("currentDate") LocalDate currentDate,
//            @Param("currentTime") LocalTime currentTime);
//    
//    @Query("""
//            SELECT new com.infy.dto.AppointmentSearchDTO(
//            t.tokenDisplay,
//            p.name,
//            p.phone,
//            p.dateOfBirth,
//            p.gender,
//            u.email,
//            d.name,
//            a.type,
//            a.status,
//            t.checkInTime,
//            ts.slotDate,
//            ts.startTime,
//            ts.endTime
//            
//            )
//            FROM Appointment a
//            LEFT JOIN a.timeSlot ts 
//            JOIN a.patient p 
//            JOIN p.user u
//            JOIN a.doctor d        
//            LEFT JOIN Token t 
//                ON t.appointment =a AND t.date=CURRENT_DATE    
//            WHERE (
//            LOWER(p.name) LIKE LOWER(CONCAT('%',:keyword,'%'))
//            OR p.phone LIKE CONCAT('%',:keyword,'%'))    
//            """)    
//    List<AppointmentSearchDTO> findByPatientNameOrPhone(String keyword);
//    
//    @Query("""
//            SELECT a FROM Appointment a where a.patient.id=:patientId
//            AND a.timeSlot.slotDate=:date
//            AND a.timeSlot.startTime=:time            
//        """)
//    Optional<Appointment> findConflictingAppointments( 
//            @Param("patientId") Long patientId,
//            @Param("date") LocalDate date,
//            @Param("time") LocalTime time
//            );
//    
//    void deleteByDoctorId(Long doctorId);
//    
//    @Query("""
//            SELECT a FROM Appointment a
//            WHERE a.timeSlot.slotDate= :date 
//            AND a.timeSlot.startTime= :startTime 
//            AND a.reminderSent=false
//            """)
//    List<Appointment> findAppointmentsForReminder(
//            @Param("date") LocalDate date,
//            @Param("startTime") LocalTime startTime);
//    
//    // Total appointments
//    @Query("""
//            SELECT COUNT(a) 
//            FROM Appointment a
//            WHERE a.doctor.id= :doctorId
//            AND a.timeSlot.slotDate
//            BETWEEN :startDate AND :endDate
//            """)
//    Long getTotalAppointments(@Param("doctorId") Long doctorId,
//            @Param("startDate") LocalDate startDate,
//            @Param("endDate") LocalDate endDate);
//    
//    // Walk-in count
//    @Query(""" 
//            Select COUNT(a) 
//            FROM Appointment a
//            WHERE a.doctor.id = :doctorId
//            AND a.type = :type
//            AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate
//            """)
//    long getWalkInCount(
//            @Param("doctorId") Long doctorId,
//            @Param("type") AppointmentType type,
//            @Param("startDate") LocalDate startDate,
//            @Param("endDate") LocalDate endDate);
//    
//    //completed and no-shows (status)
//    @Query("""
//            Select COUNT(a) 
//            FROM Appointment a
//            WHERE a.doctor.id = :doctorId
//            AND a.status = :status
//            AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate
//            """)
//    long countByAppointmentStatus(
//            @Param("doctorId") Long doctor,
//            @Param("status") AppointmentStatus status,
//            @Param("startDate") LocalDate start,
//            @Param("endDate") LocalDate end);
//    
//    // Get patient count
//    @Query("""
//            SELECT a.timeSlot.slotDate, COUNT(a)
//            FROM Appointment a
//            WHERE a.doctor.id= :doctorId
//            AND a.timeSlot.slotDate
//            BETWEEN :startDate AND :endDate
//            GROUP BY a.timeSlot.slotDate
//            ORDER BY a.timeSlot.slotDate
//            """)
//    List<Object[]> getDailyPatientCounts(
//            @Param("doctorId") Long doctorId,
//            @Param("startDate") LocalDate startDate,
//            @Param("endDate") LocalDate endDate);
//    
//    
//    Appointment findTopByPatientIdOrderByCreatedAtDesc(Long patientId);
//    
//    List<Appointment>findByPatientIdOrderByCreatedAtDesc( Long patientId);
//
//    List<Appointment>findByStatus( String status);
//}
// 

package com.infy.repository;

import com.infy.dto.AppointmentSearchDTO;
import com.infy.entity.Appointment;
import com.infy.models.AppointmentStatus;
import com.infy.models.AppointmentType;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientId(Long patientId);

    List<Appointment> findByDoctorId(Long doctorId);

    List<Appointment> findByStatus(AppointmentStatus status);

    Optional<Appointment> findByTimeSlotId(Long timeSlotId);

    List<Appointment> findByPatientIdAndStatus(
            Long patientId,
            AppointmentStatus status);

    List<Appointment> findByTimeSlot_SlotDate(LocalDate slotDate);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.status = 'BOOKED'
            AND (
                a.timeSlot.slotDate < :currentDate
                OR (
                    a.timeSlot.slotDate = :currentDate
                    AND a.timeSlot.startTime < :currentTime
                )
            )
            """)
    List<Appointment> missedAppointments(
            @Param("currentDate") LocalDate currentDate,
            @Param("currentTime") LocalTime currentTime);

    @Query("""
            SELECT new com.infy.dto.AppointmentSearchDTO(
                t.tokenDisplay,
                p.name,
                p.phone,
                p.dateOfBirth,
                p.gender,
                u.email,
                d.name,
                a.type,
                a.status,
                t.checkInTime,
                ts.slotDate,
                ts.startTime,
                ts.endTime
            )
            FROM Appointment a
            LEFT JOIN a.timeSlot ts
            JOIN a.patient p
            JOIN p.user u
            JOIN a.doctor d
            LEFT JOIN Token t
                ON t.appointment = a
                AND t.date = CURRENT_DATE
            WHERE (
                LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR p.phone LIKE CONCAT('%', :keyword, '%')
            )
            """)
    List<AppointmentSearchDTO> findByPatientNameOrPhone(
            @Param("keyword") String keyword);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.patient.id = :patientId
            AND a.timeSlot.slotDate = :date
            AND a.timeSlot.startTime = :time
            """)
    Optional<Appointment> findConflictingAppointments(
            @Param("patientId") Long patientId,
            @Param("date") LocalDate date,
            @Param("time") LocalTime time);

    void deleteByDoctorId(Long doctorId);

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.timeSlot.slotDate = :date
            AND a.timeSlot.startTime = :startTime
            AND a.reminderSent = false
            """)
    List<Appointment> findAppointmentsForReminder(
            @Param("date") LocalDate date,
            @Param("startTime") LocalTime startTime);

    @Query("""
            SELECT COUNT(a)
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
            AND a.timeSlot.slotDate
            BETWEEN :startDate AND :endDate
            """)
    Long getTotalAppointments(
            @Param("doctorId") Long doctorId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT COUNT(a)
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
            AND a.type = :type
            AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate
            """)
    long getWalkInCount(
            @Param("doctorId") Long doctorId,
            @Param("type") AppointmentType type,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            SELECT COUNT(a)
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
            AND a.status = :status
            AND a.timeSlot.slotDate BETWEEN :startDate AND :endDate
            """)
    long countByAppointmentStatus(
            @Param("doctorId") Long doctor,
            @Param("status") AppointmentStatus status,
            @Param("startDate") LocalDate start,
            @Param("endDate") LocalDate end);

    @Query("""
            SELECT a.timeSlot.slotDate, COUNT(a)
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
            AND a.timeSlot.slotDate
            BETWEEN :startDate AND :endDate
            GROUP BY a.timeSlot.slotDate
            ORDER BY a.timeSlot.slotDate
            """)
    List<Object[]> getDailyPatientCounts(
            @Param("doctorId") Long doctorId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    Appointment findTopByPatientIdOrderByCreatedAtDesc(Long patientId);

    List<Appointment> findByPatientIdOrderByCreatedAtDesc(Long patientId);

}
