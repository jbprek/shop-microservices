package com.example.platform.config;

import java.util.List;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/**
 * Stops the application before anything starts if a setting listed in {@value #PROPERTY} has no value: neither an env
 * var, a secret file ({@code /run/secrets/<NAME>}) nor a profile's default. All missing names are reported at once.
 * <p>
 * Spring itself would start with an unresolved placeholder such as {@code ${DB_URL}} as the literal value and fail
 * later with a misleading error ("'url' must start with jdbc"), or not at all (docs/adr/0022).
 */
public class RequiredSettings implements EnvironmentPostProcessor, Ordered {

	static final String PROPERTY = "shop.required-settings";

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {

		var missing = Binder.get(environment).bind(PROPERTY, Bindable.listOf(String.class)).orElse(List.of()).stream()
				.filter(StringUtils::hasText)
				.filter(name -> !StringUtils.hasText(environment.getProperty(name)))
				.toList();

		if (!missing.isEmpty()) {
			throw new IllegalStateException(("Required settings missing for profile(s) %s: %s. Set them as environment "
					+ "variables or as files in /run/secrets (see docs/configuration.md).")
					.formatted(List.of(environment.getActiveProfiles()), String.join(", ", missing)));
		}
	}

	/** After the configuration files, profiles and config imports have been loaded. */
	@Override
	public int getOrder() {
		return ConfigDataEnvironmentPostProcessor.ORDER + 10;
	}
}
