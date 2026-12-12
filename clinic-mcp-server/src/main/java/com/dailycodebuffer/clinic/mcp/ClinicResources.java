package com.dailycodebuffer.clinic.mcp;

import com.dailycodebuffer.clinic.domain.Doctor;
import com.dailycodebuffer.clinic.service.ClinicService;
import org.springframework.ai.mcp.annotation.McpComplete;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Resources are read-only context the APP (or the user) attaches to the conversation.
 * Tools are chosen by the model; resources are chosen by the app.
 */
@Component
public class ClinicResources {

    private final ClinicService clinic;

    public ClinicResources(ClinicService clinic) {
        this.clinic = clinic;
    }

    @McpResource(uri = "clinic://doctors", name = "doctor-directory", title = "Doctor directory",
            description = "Every doctor, their specialty, branch, fee and hours", mimeType = "text/markdown")
    public String doctorDirectory() {
        return "# CityCare Clinics: doctors\n\n| Id | Doctor | Specialty | Branch | Fee | Hours |\n|---|---|---|---|---|---|\n"
                + clinic.findDoctors(null, null).stream()
                .map(d -> "| %s | %s | %s | %s | ₹%d | %s |".formatted(d.getId(), d.getName(), d.getSpecialty(),
                        d.getBranch(), d.getFee(), d.hours()))
                .collect(Collectors.joining("\n"));
    }

    @McpResource(uri = "clinic://policies", name = "clinic-policies", title = "Clinic policies",
            description = "Timings, cancellation rules, fees and what to bring", mimeType = "text/markdown")
    public String policies() {
        return """
                # CityCare Clinics: policies

                - **Branches:** Andheri, Bandra, Powai (Mumbai). Open Monday to Saturday. Closed on Sundays.
                - **Slots:** 30 minutes. Please arrive 10 minutes early.
                - **Cancellation:** free up to 2 hours before the slot. Later cancellations are charged 50% of the fee.
                - **Payment:** UPI, card or cash at the reception desk.
                - **Bring:** a photo ID, previous prescriptions and reports.
                - **Emergencies:** this assistant does not handle emergencies. Call 108 or go to the nearest hospital.
                """;
    }

    @McpResource(uri = "clinic://doctors/{doctorId}", name = "doctor-profile", title = "Doctor profile",
            description = "One doctor's profile", mimeType = "text/markdown")
    public String doctorProfile(String doctorId) {
        Doctor d = clinic.doctor(doctorId);
        return """
                # %s
                - Specialty: %s
                - Branch: %s
                - Fee: ₹%d
                - Languages: %s
                - Hours: %s (Mon–Sat)
                """.formatted(d.getName(), d.getSpecialty(), d.getBranch(), d.getFee(), d.getLanguages(), d.hours());
    }

    /** Autocomplete for the {doctorId} part of the URI: type "dr-m" and get "dr-mehta". */
    @McpComplete(uri = "clinic://doctors/{doctorId}")
    public List<String> completeDoctorId(String prefix) {
        return clinic.findDoctors(null, null).stream()
                .map(Doctor::getId)
                .filter(id -> id.startsWith(prefix == null ? "" : prefix.toLowerCase()))
                .toList();
    }
}
