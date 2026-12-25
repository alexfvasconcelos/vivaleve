package com.vivaleve.compartilhado.config;

import java.time.Clock;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RelogioConfig {
    @Bean
    public Clock relogio() {
        return Clock.system(ZoneOffset.UTC);
    }
}
