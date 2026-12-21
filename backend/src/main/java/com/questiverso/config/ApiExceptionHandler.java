package com.questiverso.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, String> errors = new LinkedHashMap<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			errors.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return handleExceptionInternal(ex, fieldProblem(status, errors), headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		if (ex instanceof MethodArgumentTypeMismatchException mismatch && mismatch.getParameter()
			.hasParameterAnnotation(PathVariable.class)) {
			return handleExceptionInternal(ex,
					ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Não encontramos o que você pediu"),
					headers, HttpStatus.NOT_FOUND, request);
		}
		String detail = ex.getPropertyName() == null ? "Um dos valores informados não é válido"
				: "O valor de " + ex.getPropertyName() + " não é válido";
		return handleExceptionInternal(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail),
				headers, HttpStatus.BAD_REQUEST, request);
	}

	@ExceptionHandler
	ProblemDetail handleInvalidField(InvalidFieldException ex) {
		return fieldProblem(ex.getStatus(), Map.of(ex.getField(), ex.getMessage()));
	}

	@ExceptionHandler
	ProblemDetail handleNotFound(NotFoundException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handleGone(GoneException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.GONE, ex.getMessage());
	}

	@ExceptionHandler
	ResponseEntity<ProblemDetail> handleTooManyRequests(TooManyRequestsException ex) {
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
			.header(HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, ex.getRetryAfter().toSeconds())))
			.body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage()));
	}

	@ExceptionHandler
	ProblemDetail handleForbidden(ForbiddenException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail handleBadCredentials(BadCredentialsException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos");
	}

	@ExceptionHandler
	ProblemDetail handleSuspended(LockedException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Esta conta está suspensa");
	}

	@ExceptionHandler
	ProblemDetail handleUnauthenticated(AuthenticationException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Entre na sua conta para continuar");
	}

	@ExceptionHandler
	ProblemDetail handleAuthenticationFailure(InternalAuthenticationServiceException ex) {
		logger.error("Authentication could not be processed", ex);
		return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"Não foi possível entrar agora. Tente de novo em instantes");
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return handleExceptionInternal(ex, fieldProblem(status, Map.of("file", "Use uma imagem de até 5 MB")), headers,
				status, request);
	}

	@ExceptionHandler
	ProblemDetail handleCsrf(CsrfException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Token CSRF ausente ou inválido");
	}

	@ExceptionHandler
	ProblemDetail handleAccessDenied(AccessDeniedException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Você não tem permissão para isso");
	}

	@ExceptionHandler
	ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
		String reference = MDC.get(RequestIdFilter.KEY);
		logger.error("Unexpected error on " + request.getMethod() + " " + request.getRequestURI(), ex);
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"Algo deu errado do nosso lado. Tente de novo em instantes");
		problem.setProperty("reference", reference);
		return problem;
	}

	private ProblemDetail fieldProblem(HttpStatusCode status, Map<String, String> errors) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Confira os campos informados");
		problem.setProperty("errors", errors);
		return problem;
	}

}
