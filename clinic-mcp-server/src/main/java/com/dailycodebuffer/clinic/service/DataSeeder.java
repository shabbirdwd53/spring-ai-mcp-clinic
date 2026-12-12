package com.dailycodebuffer.clinic.service;

import com.dailycodebuffer.clinic.domain.Appointment;
import com.dailycodebuffer.clinic.domain.AppointmentRepository;
import com.dailycodebuffer.clinic.domain.Doctor;
import com.dailycodebuffer.clinic.domain.DoctorRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Seeds a small, realistic clinic every time the app starts (in-memory H2). */
@Component
public class DataSeeder implements CommandLineRunner {

    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final Clock clock;

    public DataSeeder(DoctorRepository doctors, AppointmentRepository appointments, Clock clock) {
        this.doctors = doctors;
        this.appointments = appointments;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        doctors.saveAll(List.of(
                doctor("dr-mehta", "Dr. Ananya Mehta", "Dentist", "Andheri", 800, "English, Hindi, Marathi", 10, 13, 17, 20),
                doctor("dr-kulkarni", "Dr. Rohan Kulkarni", "Dentist", "Powai", 700, "English, Marathi", 9, 12, 16, 19),
                doctor("dr-iyer", "Dr. Kavya Iyer", "Dermatologist", "Bandra", 1200, "English, Tamil, Hindi", 11, 14, 17, 20),
                doctor("dr-shaikh", "Dr. Imran Shaikh", "General Physician", "Andheri", 500, "English, Hindi, Urdu", 9, 13, 18, 21),
                doctor("dr-fernandes", "Dr. Neha Fernandes", "Pediatrician", "Bandra", 900, "English, Konkani, Hindi", 10, 13, 16, 19),
                doctor("dr-rao", "Dr. Vikram Rao", "Cardiologist", "Powai", 1500, "English, Telugu, Hindi", 10, 13, 17, 19),
                doctor("dr-joshi", "Dr. Sneha Joshi", "Orthopedic", "Andheri", 1000, "English, Hindi, Gujarati", 9, 12, 17, 20),
                doctor("dr-patel", "Dr. Arjun Patel", "ENT Specialist", "Bandra", 800, "English, Gujarati, Hindi", 10, 13, 18, 21)));

        // Pick the next working day (the clinic is closed on Sundays) so the demo always has a busy evening.
        LocalDate next = LocalDate.now(clock).plusDays(1);
        if (next.getDayOfWeek() == DayOfWeek.SUNDAY) {
            next = next.plusDays(1);
        }
        LocalDate later = next.plusDays(1).getDayOfWeek() == DayOfWeek.SUNDAY ? next.plusDays(2) : next.plusDays(1);

        appointments.saveAll(List.of(
                // Dr. Mehta's evening is nearly full: only 6:30 PM and 7:30 PM are left.
                appt("APT-1001", "dr-mehta", "Priya Nair", "9820011111", next, "17:00", "Cleaning"),
                appt("APT-1002", "dr-mehta", "Karan Malhotra", "9820022222", next, "17:30", "Toothache"),
                appt("APT-1003", "dr-mehta", "Fatima Khan", "9820033333", next, "18:00", "Filling"),
                appt("APT-1004", "dr-mehta", "Aditya Desai", "9820044444", next, "19:00", "Root canal follow-up"),
                // A patient who already has a booking (for "show my appointments" and "cancel").
                appt("APT-1005", "dr-shaikh", "Rahul Sharma", "9876543210", later, "11:00", "Fever and cough"),
                appt("APT-1006", "dr-iyer", "Rahul Sharma", "9876543210", later, "18:00", "Skin rash"),
                // A few more so the receptionist's daily schedule looks real.
                appt("APT-1007", "dr-shaikh", "Meera Pillai", "9820055555", next, "09:30", "Blood pressure check"),
                appt("APT-1008", "dr-shaikh", "Sanjay Gupta", "9820066666", next, "10:00", "Diabetes review"),
                appt("APT-1009", "dr-shaikh", "Anjali Rao", "9820077777", next, "12:00", "Viral fever")));
    }

    private static Doctor doctor(String id, String name, String specialty, String branch, int fee, String languages,
                                 int mStart, int mEnd, int eStart, int eEnd) {
        return new Doctor(id, name, specialty, branch, fee, languages,
                LocalTime.of(mStart, 0), LocalTime.of(mEnd, 0), LocalTime.of(eStart, 0), LocalTime.of(eEnd, 0));
    }

    private static Appointment appt(String id, String doctorId, String patient, String phone,
                                    LocalDate date, String time, String reason) {
        return new Appointment(id, doctorId, patient, phone, date.atTime(LocalTime.parse(time)), reason);
    }
}
