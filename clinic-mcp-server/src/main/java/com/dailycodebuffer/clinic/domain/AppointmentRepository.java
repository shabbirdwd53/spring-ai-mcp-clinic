package com.dailycodebuffer.clinic.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, String> {

    List<Appointment> findByDoctorIdAndStatusAndStartsAtBetweenOrderByStartsAt(
            String doctorId, Appointment.Status status, LocalDateTime from, LocalDateTime to);

    List<Appointment> findByPhoneAndStatusAndStartsAtAfterOrderByStartsAt(
            String phone, Appointment.Status status, LocalDateTime after);

    boolean existsByDoctorIdAndStartsAtAndStatus(String doctorId, LocalDateTime startsAt, Appointment.Status status);
}
