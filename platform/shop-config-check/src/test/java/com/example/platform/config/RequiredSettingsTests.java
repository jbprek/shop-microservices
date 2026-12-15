package com.example.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class RequiredSettingsTests {

	final RequiredSettings check = new RequiredSettings();

	@Test
	void reportsEveryMissingOrEmptySettingAtOnce() {

		var environment = environment(Map.of(RequiredSettings.PROPERTY, "DB_URL, DB_PASSWORD,KAFKA_BOOTSTRAP_SERVERS",
				"DB_URL", "jdbc:postgresql://db/shop", "DB_PASSWORD", ""));
		environment.setActiveProfiles("prod", "deployed");

		assertThatIllegalStateException().isThrownBy(() -> check.postProcessEnvironment(environment, new SpringApplication()))
				.withMessageContaining("[prod, deployed]")
				.withMessageContaining("DB_PASSWORD, KAFKA_BOOTSTRAP_SERVERS")
				.withMessageNotContaining("DB_URL,");
	}

	@Test
	void resolvesSettingsThroughPlaceholders() {

		var environment = environment(Map.of(RequiredSettings.PROPERTY, "DB_URL", "DB_URL", "${DB_HOST_URL}",
				"DB_HOST_URL", "jdbc:postgresql://db/shop"));

		assertThatCode(() -> check.postProcessEnvironment(environment, new SpringApplication())).doesNotThrowAnyException();
	}

	@Test
	void passesWhenNothingIsRequired() {

		assertThatCode(() -> check.postProcessEnvironment(environment(Map.of()), new SpringApplication()))
				.doesNotThrowAnyException();
		assertThatCode(() -> check.postProcessEnvironment(environment(Map.of(RequiredSettings.PROPERTY, "")),
				new SpringApplication())).doesNotThrowAnyException();
	}

	@Test
	void runsAfterTheConfigurationFilesAreLoaded() {
		assertThat(check.getOrder()).isGreaterThan(
				org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor.ORDER);
	}

	private static StandardEnvironment environment(Map<String, Object> properties) {
		var environment = new StandardEnvironment();
		environment.getPropertySources().addFirst(new MapPropertySource("test", properties));
		return environment;
	}
}
