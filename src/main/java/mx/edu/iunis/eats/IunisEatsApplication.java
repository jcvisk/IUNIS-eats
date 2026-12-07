package mx.edu.iunis.eats;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class IunisEatsApplication {

    public static void main(String[] args) {
        SpringApplication.run(IunisEatsApplication.class, args);
    }

    @Bean
    public CommandLineRunner testVapid(@Value("${vapid.public-key}") String publicKey) {
        return args -> {
            System.out.println("✅ VAPID PUBLIC KEY: " + publicKey.substring(0, 10) + "...");
        };
    }
}