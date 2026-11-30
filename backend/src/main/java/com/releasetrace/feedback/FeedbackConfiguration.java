package com.releasetrace.feedback;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeedbackConfiguration {
    @Bean
    Clock feedbackClock() {
        return Clock.systemUTC();
    }
}
