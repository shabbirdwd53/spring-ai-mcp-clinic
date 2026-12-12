package com.dailycodebuffer.clinic.mcp;

import com.dailycodebuffer.clinic.domain.Appointment;
import com.dailycodebuffer.clinic.domain.Doctor;
import com.dailycodebuffer.clinic.service.ClinicService;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.mcp.annotation.context.McpSyncRequestContext;
import org.springframework.ai.mcp.annotation.context.StructuredElicitResult;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The MCP face of the clinic. Every method here is a thin wrapper over ClinicService:
 * the annotation is what turns a Java method into something an AI assistant can call.
 */
@Component
public class ClinicTools {

    private static final DateTimeFormatter NICE = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a");

    private final ClinicService clinic;

    public ClinicTools(ClinicService clinic) {
        this.clinic = clinic;
    }

    // ---------- Read-only tools ----------

    @McpTool(name = "find_doctors",
            description = """
                    Find clinic doctors by specialty and/or branch. Both filters are optional.
                    Specialties: Dentist, Dermatologist, General Physician, Pediatrician, Cardiologist, Orthopedic, ENT Specialist.
                    Branches: Andheri, Bandra, Powai.""",
            annotations = @McpTool.McpAnnotations(title = "Find doctors", readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<DoctorView> findDoctors(
            @McpToolParam(description = "Specialty, e.g. Dentist", required = false) String specialty,
            @McpToolParam(description = "Branch, e.g. Andheri", required = false) String branch) {
        return clinic.findDoctors(specialty, branch).stream().map(DoctorView::of).toList();
    }

    @McpTool(name = "available_slots",
            description = "List the free 30-minute slots for one doctor on one day. The clinic is closed on Sundays.",
            annotations = @McpTool.McpAnnotations(title = "Available slots", readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public SlotsView availableSlots(
            @McpToolParam(description = "Doctor id from find_doctors, e.g. dr-mehta") String doctorId,
            @McpToolParam(description = "'today', 'tomorrow' or a date as YYYY-MM-DD") String date) {
        LocalDate day = clinic.resolveDate(date);
        Doctor doctor = clinic.doctor(doctorId);
        return new SlotsView(doctor.getId(), doctor.getName(), day.toString(), day.getDayOfWeek().toString(),
                clinic.availableSlots(doctorId, day).stream().map(LocalTime::toString).toList());
    }

    @McpTool(name = "find_earliest_slot",
            description = "Search every matching doctor over the next few days and return the earliest free slot. "
                    + "Use this when the patient says 'as soon as possible'.",
            annotations = @McpTool.McpAnnotations(title = "Earliest slot", readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public String findEarliestSlot(
            McpSyncRequestContext context,
            @McpToolParam(description = "Specialty, e.g. Dentist") String specialty,
            @McpToolParam(description = "Branch, e.g. Andheri", required = false) String branch,
            @McpToolParam(description = "How many days ahead to search (default 7)", required = false) Integer days) {

        List<Doctor> matches = clinic.findDoctors(specialty, branch);
        int horizon = days == null ? 7 : Math.min(days, 14);
        context.info("Searching " + matches.size() + " doctor(s) over " + horizon + " days");

        Doctor bestDoctor = null;
        LocalDate bestDay = null;
        LocalTime bestTime = null;
        for (int i = 0; i < matches.size(); i++) {
            Doctor doctor = matches.get(i);
            final int done = i;
            context.progress(p -> p.progress(done).total(matches.size()).message("Checking " + doctor.getName()));
            for (int d = 0; d <= horizon; d++) {
                LocalDate day = clinic.now().toLocalDate().plusDays(d);
                var slots = clinic.availableSlots(doctor.getId(), day);
                if (!slots.isEmpty()) {
                    if (bestDay == null || day.atTime(slots.getFirst()).isBefore(bestDay.atTime(bestTime))) {
                        bestDoctor = doctor;
                        bestDay = day;
                        bestTime = slots.getFirst();
                    }
                    break;
                }
            }
        }
        context.progress(p -> p.progress(matches.size()).total(matches.size()).message("Done"));

        if (bestDoctor == null) {
            return "No free slot found for " + specialty + " in the next " + horizon + " days.";
        }
        return "Earliest: %s (%s, %s) on %s at %s. Fee ₹%d.".formatted(bestDoctor.getName(), bestDoctor.getId(),
                bestDoctor.getBranch(), bestDay, bestTime, bestDoctor.getFee());
    }

    @McpTool(name = "my_appointments",
            description = "List a patient's upcoming appointments by their phone number.",
            annotations = @McpTool.McpAnnotations(title = "My appointments", readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<AppointmentView> myAppointments(
            @McpToolParam(description = "Patient's 10-digit phone number") String phone) {
        return clinic.upcomingFor(phone).stream().map(this::view).toList();
    }

    // ---------- Tools that change data ----------

    @McpTool(name = "book_appointment",
            description = """
                    Book an appointment in a free slot. Check available_slots first.
                    The server asks the user directly for the patient's name and phone,
                    so do not ask for them in chat unless the server says it could not.""",
            annotations = @McpTool.McpAnnotations(title = "Book appointment",
                    readOnlyHint = false, destructiveHint = false, idempotentHint = false, openWorldHint = false))
    public String bookAppointment(
            McpSyncRequestContext context,
            @McpToolParam(description = "Doctor id, e.g. dr-mehta") String doctorId,
            @McpToolParam(description = "'today', 'tomorrow' or YYYY-MM-DD") String date,
            @McpToolParam(description = "Start time as HH:mm (24h), must be a free slot, e.g. 18:30") String time,
            @McpToolParam(description = "Short reason for the visit", required = false) String reason,
            @McpToolParam(description = "Only if the client cannot show forms: patient's full name", required = false) String patientName,
            @McpToolParam(description = "Only if the client cannot show forms: patient's phone", required = false) String phone) {

        Doctor doctor = clinic.doctor(doctorId);
        LocalDate day = clinic.resolveDate(date);
        LocalTime start = LocalTime.parse(time);
        clinic.requireBookable(doctorId, day, start); // fail fast, before we bother the patient

        String summary = "%s (%s) at %s, %s. Fee ₹%d.".formatted(
                doctor.getName(), doctor.getSpecialty(), doctor.getBranch(), day.atTime(start).format(NICE), doctor.getFee());

        // Elicitation: the SERVER asks the HUMAN for details, mid-call. The model never sees the form.
        if (context.elicitEnabled()) {
            StructuredElicitResult<PatientDetails> answer;
            try {
                answer = context.elicit(e -> e.message("Confirm booking with " + summary
                        + " Enter the patient's details to confirm."), PatientDetails.class);
            } catch (RuntimeException timeout) { // the human didn't answer within spring.ai.mcp.server.request-timeout
                return "Booking NOT made: the patient didn't fill in the form in time. Do not retry on your own; ask the user first.";
            }
            if (answer.action() != ElicitResult.Action.ACCEPT) {
                return "Booking NOT made: the user chose to " + answer.action().name().toLowerCase() + ".";
            }
            patientName = answer.structuredContent().fullName();
            phone = answer.structuredContent().phone();
        } else if (patientName == null || phone == null) {
            throw new IllegalArgumentException(
                    "This client cannot show forms. Ask the user for patientName and phone, then call again.");
        }

        Appointment saved = clinic.book(doctorId, day, start, patientName, phone, reason);
        context.info("Booked " + saved.getId());
        return "Booked ✅ %s for %s with %s. Please arrive 10 minutes early. SMS sent to the patient's phone."
                .formatted(saved.getId(), saved.getPatientName(), summary);
    }

    @McpTool(name = "cancel_appointment",
            description = "Cancel an upcoming appointment. Needs the appointment id and the phone it was booked with.",
            annotations = @McpTool.McpAnnotations(title = "Cancel appointment",
                    readOnlyHint = false, destructiveHint = true, idempotentHint = true, openWorldHint = false))
    public String cancelAppointment(
            @McpToolParam(description = "Appointment id, e.g. APT-1005") String appointmentId,
            @McpToolParam(description = "Phone number used for the booking") String phone) {
        Appointment cancelled = clinic.cancel(appointmentId, phone);
        return "Cancelled %s (%s on %s).".formatted(cancelled.getId(),
                clinic.doctor(cancelled.getDoctorId()).getName(), cancelled.getStartsAt().format(NICE));
    }

    // ---------- Receptionist tool ----------

    @McpTool(name = "doctor_schedule",
            description = "Receptionist view: every booked appointment for one doctor on one day.",
            annotations = @McpTool.McpAnnotations(title = "Doctor schedule", readOnlyHint = true, destructiveHint = false, openWorldHint = false))
    public List<AppointmentView> doctorSchedule(
            @McpToolParam(description = "Doctor id, e.g. dr-shaikh") String doctorId,
            @McpToolParam(description = "'today', 'tomorrow' or YYYY-MM-DD") String date) {
        return clinic.schedule(doctorId, clinic.resolveDate(date)).stream().map(this::view).toList();
    }

    private AppointmentView view(Appointment a) {
        Doctor d = clinic.doctor(a.getDoctorId());
        return new AppointmentView(a.getId(), d.getName(), d.getBranch(), a.getStartsAt().format(NICE),
                a.getPatientName(), a.getReason());
    }

    // ---------- Shapes the AI sees ----------

    public record DoctorView(String id, String name, String specialty, String branch, int feeInr,
                             String languages, String hours) {
        static DoctorView of(Doctor d) {
            return new DoctorView(d.getId(), d.getName(), d.getSpecialty(), d.getBranch(), d.getFee(),
                    d.getLanguages(), d.hours());
        }
    }

    public record SlotsView(String doctorId, String doctorName, String date, String dayOfWeek, List<String> freeSlots) {
    }

    public record AppointmentView(String id, String doctor, String branch, String when, String patient, String reason) {
    }

    /** The form the user fills in. Spring AI turns this record into a JSON schema for the client. */
    public record PatientDetails(String fullName, String phone) {
    }
}
