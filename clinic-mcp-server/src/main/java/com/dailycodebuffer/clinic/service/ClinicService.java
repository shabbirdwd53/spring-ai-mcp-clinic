package com.dailycodebuffer.clinic.service;

import com.dailycodebuffer.clinic.domain.Appointment;
import com.dailycodebuffer.clinic.domain.AppointmentRepository;
import com.dailycodebuffer.clinic.domain.Doctor;
import com.dailycodebuffer.clinic.domain.DoctorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Plain business logic. It knows nothing about AI or MCP:
 * the REST controller and the MCP tools both call this same class.
 */
@Service
public class ClinicService {

    public static final int SLOT_MINUTES = 30;

    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final Clock clock;
    private final AtomicInteger nextId = new AtomicInteger(1041);

    public ClinicService(DoctorRepository doctors, AppointmentRepository appointments, Clock clock) {
        this.doctors = doctors;
        this.appointments = appointments;
        this.clock = clock;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public List<Doctor> findDoctors(String specialty, String branch) {
        return doctors.findAll().stream()
                .filter(d -> matches(d.getSpecialty(), specialty))
                .filter(d -> matches(d.getBranch(), branch))
                .toList();
    }

    public Doctor doctor(String doctorId) {
        return doctors.findById(doctorId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown doctor '" + doctorId + "'. Use find_doctors to get valid doctor ids."));
    }

    /** Accepts "today", "tomorrow" or an ISO date like 2026-12-05. */
    public LocalDate resolveDate(String date) {
        if (date == null || date.isBlank() || date.equalsIgnoreCase("today")) {
            return now().toLocalDate();
        }
        if (date.equalsIgnoreCase("tomorrow")) {
            return now().toLocalDate().plusDays(1);
        }
        try {
            return LocalDate.parse(date.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Date must be 'today', 'tomorrow' or YYYY-MM-DD, got '" + date + "'.");
        }
    }

    public List<LocalTime> availableSlots(String doctorId, LocalDate date) {
        Doctor doctor = doctor(doctorId);
        if (date.getDayOfWeek().getValue() == 7) {
            return List.of(); // clinic is closed on Sundays
        }
        var booked = appointments.findByDoctorIdAndStatusAndStartsAtBetweenOrderByStartsAt(
                        doctorId, Appointment.Status.BOOKED, date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .stream().map(a -> a.getStartsAt().toLocalTime()).toList();

        List<LocalTime> free = new ArrayList<>();
        addSlots(free, doctor.getMorningStart(), doctor.getMorningEnd());
        addSlots(free, doctor.getEveningStart(), doctor.getEveningEnd());
        LocalDateTime now = now();
        return free.stream()
                .filter(t -> !booked.contains(t))
                .filter(t -> date.atTime(t).isAfter(now))
                .toList();
    }

    @Transactional
    public Appointment book(String doctorId, LocalDate date, LocalTime time,
                            String patientName, String phone, String reason) {
        requireBookable(doctorId, date, time);
        if (patientName == null || patientName.isBlank()) {
            throw new IllegalArgumentException("Patient name is required.");
        }
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (digits.length() < 10) {
            throw new IllegalArgumentException("A valid 10-digit phone number is required.");
        }
        var appointment = new Appointment("APT-" + nextId.incrementAndGet(), doctorId,
                patientName.trim(), digits.substring(digits.length() - 10), date.atTime(time), reason);
        return appointments.save(appointment);
    }

    /** Throws a clear error if this slot can't be booked. Called before we ask the patient anything. */
    public void requireBookable(String doctorId, LocalDate date, LocalTime time) {
        if (!availableSlots(doctorId, date).contains(time)) {
            throw new IllegalArgumentException("%s is not free with %s on %s. Free slots: %s".formatted(
                    time, doctor(doctorId).getName(), date, availableSlots(doctorId, date)));
        }
    }

    public List<Appointment> upcomingFor(String phone) {
        String digits = phone.replaceAll("\\D", "");
        String last10 = digits.length() >= 10 ? digits.substring(digits.length() - 10) : digits;
        return appointments.findByPhoneAndStatusAndStartsAtAfterOrderByStartsAt(
                last10, Appointment.Status.BOOKED, now());
    }

    @Transactional
    public Appointment cancel(String appointmentId, String phone) {
        Appointment appointment = appointments.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("No appointment with id " + appointmentId));
        if (!appointment.getPhone().equals(phone.replaceAll("\\D", "").replaceFirst("^\\d*(\\d{10})$", "$1"))) {
            throw new IllegalArgumentException("Phone number does not match this appointment.");
        }
        if (appointment.getStatus() == Appointment.Status.CANCELLED) {
            throw new IllegalArgumentException("Appointment " + appointmentId + " is already cancelled.");
        }
        appointment.cancel();
        return appointments.save(appointment);
    }

    public List<Appointment> schedule(String doctorId, LocalDate date) {
        doctor(doctorId);
        return appointments.findByDoctorIdAndStatusAndStartsAtBetweenOrderByStartsAt(
                doctorId, Appointment.Status.BOOKED, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    public List<Appointment> allAppointments() {
        return appointments.findAll().stream()
                .sorted((a, b) -> a.getStartsAt().compareTo(b.getStartsAt()))
                .toList();
    }

    private static void addSlots(List<LocalTime> out, LocalTime start, LocalTime end) {
        for (LocalTime t = start; t.plusMinutes(SLOT_MINUTES).compareTo(end) <= 0; t = t.plusMinutes(SLOT_MINUTES)) {
            out.add(t);
        }
    }

    private static boolean matches(String value, String filter) {
        return filter == null || filter.isBlank()
                || value.toLowerCase().contains(filter.trim().toLowerCase())
                || filter.trim().toLowerCase().contains(value.toLowerCase());
    }
}
