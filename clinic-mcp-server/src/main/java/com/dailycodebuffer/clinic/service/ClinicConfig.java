package com.dailycodebuffer.clinic.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClinicConfig {

    /** The clinic runs on Mumbai time, whatever timezone the server is in. */
    @Bean
    Clock clinicClock() {
        return Clock.system(ZoneId.of("Asia/Kolkata"));
    }
}
