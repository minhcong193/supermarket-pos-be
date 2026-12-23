package minhtc.vn.supermarketposbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SupermarketPosBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupermarketPosBackendApplication.class, args);
    }

}
