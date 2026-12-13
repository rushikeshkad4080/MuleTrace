package com.muledetection;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// This is where the app starts. Keeping this class above the other packages lets Spring find
// the controllers, services and database code when it starts up.
@SpringBootApplication
public class MoneyMuleDetectionApplication {
    public static void main(String[] args) {
        SpringApplication.run(MoneyMuleDetectionApplication.class, args);
    }
}
