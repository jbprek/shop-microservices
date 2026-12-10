package com.example.shop.inventory.adapter.in.web;

import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.ResourceNotFoundException;

/**
 * Translates domain-level failures into RFC 9457 problem details for all REST adapters.
 * <p>
 * Each service has its own copy (services do not share web code). Bean validation errors ({@code @Valid}) are
 * rendered by Spring MVC itself because
 * {@code spring.mvc.problemdetails.enabled=true}.
 */
@PrimaryAdapter
@RestControllerAdvice
class ApiExceptionHandler {

	@ExceptionHandler(ResourceNotFoundException.class)
	ProblemDetail notFound(ResourceNotFoundException ex) {
		return problem(HttpStatus.NOT_FOUND, "Resource not found", ex.getMessage());
	}

	@ExceptionHandler(DomainException.class)
	ProblemDetail ruleViolated(DomainException ex) {
		return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Business rule violated", ex.getMessage());
	}

	/**
	 * Value objects reject invalid input with {@link IllegalArgumentException} (e.g. a malformed SKU).
	 */
	@ExceptionHandler(IllegalArgumentException.class)
	ProblemDetail invalidInput(IllegalArgumentException ex) {
		return problem(HttpStatus.BAD_REQUEST, "Invalid input", ex.getMessage());
	}

	private static ProblemDetail problem(HttpStatus status, String title, String detail) {

		var problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setTitle(title);

		return problem;
	}
}
