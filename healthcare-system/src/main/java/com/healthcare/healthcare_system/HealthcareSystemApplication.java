package com.healthcare.healthcare_system;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class HealthcareSystemApplication {

	public static void main(String[] args) {
		loadDotEnvIfPresent();
		SpringApplication.run(HealthcareSystemApplication.class, args);
	}

	/**
	 * Loads variables from an untracked local .env file (in cwd or parent directory)
	 * so `mvn spring-boot:run` works out of the box without manual shell exports.
	 * Existing OS environment variables and JVM -D properties always take precedence.
	 */
	private static void loadDotEnvIfPresent() {
		Path[] candidates = {
			Path.of(".env"),
			Path.of("..", ".env")
		};
		for (Path candidate : candidates) {
			if (Files.isRegularFile(candidate)) {
				try {
					List<String> lines = Files.readAllLines(candidate, StandardCharsets.UTF_8);
					for (String raw : lines) {
						String line = raw.trim();
						if (line.isEmpty() || line.startsWith("#")) {
							continue;
						}
						int eqIdx = line.indexOf('=');
						if (eqIdx <= 0) {
							continue;
						}
						String key = line.substring(0, eqIdx).trim();
						String value = line.substring(eqIdx + 1).trim();
						if ((value.startsWith("\"") && value.endsWith("\""))
								|| (value.startsWith("'") && value.endsWith("'"))) {
							if (value.length() >= 2) {
								value = value.substring(1, value.length() - 1);
							}
						}
						if (!key.isEmpty() && System.getenv(key) == null && System.getProperty(key) == null) {
							System.setProperty(key, value);
						}
					}
				} catch (IOException ignored) {
					// Fall back to standard Spring Boot property/env resolution
				}
				break;
			}
		}
	}

}

