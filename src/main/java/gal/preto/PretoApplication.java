package gal.preto;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.*;

@SpringBootApplication
@EnableScheduling
@EnableRetry
@EnableAsync
public class PretoApplication {

    public static void main(String[] args) { SpringApplication.run(PretoApplication.class, args); }

    @Bean
    Clock reloxo() { return Clock.systemUTC(); }
}
