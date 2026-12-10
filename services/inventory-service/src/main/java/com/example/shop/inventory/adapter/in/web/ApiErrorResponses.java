package com.example.shop.inventory.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.http.ProblemDetail;

/**
 * Reusable OpenAPI meta-annotations for the error responses produced by {@link ApiExceptionHandler}, so controllers
 * document them consistently with one line each.
 * <p>
 * Example: {@code @ApiErrorResponses.NotFound @ApiErrorResponses.RuleViolation}
 */
public final class ApiErrorResponses {

	private ApiErrorResponses() {}

	public static final String PROBLEM_JSON = "application/problem+json";

	/** {@code 400} – malformed request or failed bean/value-object validation. */
	@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE })
	@Retention(RetentionPolicy.RUNTIME)
	@ApiResponse(responseCode = "400", description = "Invalid input",
			content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
	public @interface BadRequest {}

	/** {@code 404} – the addressed aggregate does not exist. */
	@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE })
	@Retention(RetentionPolicy.RUNTIME)
	@ApiResponse(responseCode = "404", description = "Resource not found",
			content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
	public @interface NotFound {}

	/** {@code 422} – a business rule (aggregate invariant or use-case policy) was violated. */
	@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE })
	@Retention(RetentionPolicy.RUNTIME)
	@ApiResponse(responseCode = "422", description = "Business rule violated",
			content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
	public @interface RuleViolation {}
}
