package com.dailycodebuffer.clinic.api;

import com.dailycodebuffer.clinic.domain.Appointment;
import com.dailycodebuffer.clinic.domain.Doctor;
import com.dailycodebuffer.clinic.service.ClinicService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The clinic's normal REST API. Same ClinicService as the MCP tools. */
@RestController
@RequestMapping("/api")
public class ClinicController {

    private final ClinicService clinic;

    public ClinicController(ClinicService clinic) {
        this.clinic = clinic;
    }

    @GetMapping("/doctors")
    public List<Doctor> doctors(@RequestParam(required = false) String specialty,
                                @RequestParam(required = false) String branch) {
        return clinic.findDoctors(specialty, branch);
    }

    @GetMapping("/appointments")
    public List<Appointment> appointments() {
        return clinic.allAppointments();
    }
}
