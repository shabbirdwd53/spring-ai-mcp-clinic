package com.dailycodebuffer.clinic.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.LocalTime;

@Entity
public class Doctor {

    @Id
    private String id;            // e.g. "dr-mehta"
    private String name;          // "Dr. Ananya Mehta"
    private String specialty;     // "Dentist"
    private String branch;        // "Andheri"
    private int fee;              // consultation fee in INR
    private String languages;     // "English, Hindi, Marathi"
    private LocalTime morningStart;
    private LocalTime morningEnd;
    private LocalTime eveningStart;
    private LocalTime eveningEnd;

    protected Doctor() {
    }

    public Doctor(String id, String name, String specialty, String branch, int fee, String languages,
                  LocalTime morningStart, LocalTime morningEnd, LocalTime eveningStart, LocalTime eveningEnd) {
        this.id = id;
        this.name = name;
        this.specialty = specialty;
        this.branch = branch;
        this.fee = fee;
        this.languages = languages;
        this.morningStart = morningStart;
        this.morningEnd = morningEnd;
        this.eveningStart = eveningStart;
        this.eveningEnd = eveningEnd;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getSpecialty() { return specialty; }
    public String getBranch() { return branch; }
    public int getFee() { return fee; }
    public String getLanguages() { return languages; }
    public LocalTime getMorningStart() { return morningStart; }
    public LocalTime getMorningEnd() { return morningEnd; }
    public LocalTime getEveningStart() { return eveningStart; }
    public LocalTime getEveningEnd() { return eveningEnd; }

    public String hours() {
        return "%s–%s and %s–%s".formatted(morningStart, morningEnd, eveningStart, eveningEnd);
    }
}
