package org.uam.sistemahorarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SistemaHorariosApplication {

    public static void main(String[] args) {
        SpringApplication.run(SistemaHorariosApplication.class, args);
    }

}
