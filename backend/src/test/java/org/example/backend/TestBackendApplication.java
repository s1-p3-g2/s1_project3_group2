package org.example.backend;

import org.springframework.boot.SpringApplication;

// Launches the application with Testcontainers; not a JUnit test class.
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public class TestBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(BackendApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
