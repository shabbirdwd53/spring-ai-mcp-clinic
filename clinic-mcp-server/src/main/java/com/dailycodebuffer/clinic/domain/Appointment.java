package com.dailycodebuffer.clinic.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

import java.time.LocalDateTime;

@Entity
public class Appointment {

    public enum Status { BOOKED, CANCELLED }

    @Id
    private String id;            // e.g. "APT-1042"
    private String doctorId;
    private String patientName;
    private String phone;
    private LocalDateTime startsAt;
    private String reason;
    @Enumerated(EnumType.STRING)
    private Status status;

    protected Appointment() {
    }

    public Appointment(String id, String doctorId, String patientName, String phone,
                       LocalDateTime startsAt, String reason) {
        this.id = id;
        this.doctorId = doctorId;
        this.patientName = patientName;
        this.phone = phone;
        this.startsAt = startsAt;
        this.reason = reason;
        this.status = Status.BOOKED;
    }

    public void cancel() { this.status = Status.CANCELLED; }

    public String getId() { return id; }
    public String getDoctorId() { return doctorId; }
    public String getPatientName() { return patientName; }
    public String getPhone() { return phone; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public String getReason() { return reason; }
    public Status getStatus() { return status; }
}
