package com.shiel.campaignapi.exception;

import org.springframework.web.multipart.MaxUploadSizeExceededException;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {
	private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(UserNotFoundException.class)
	public ResponseEntity<Map<String, Object>> handleUserNotFoundException(UserNotFoundException ex) {
		Map<String, Object> body = new HashMap<>();
		body.put("type", "about:blank");
		body.put("title", ex.getTitle());
		body.put("detail", ex.getMessage());
		body.put("status", ex.getStatus());
		body.put("instance", "/api/auth/signin");

		return ResponseEntity.status(ex.getStatus()).body(body);
	}

	@ExceptionHandler(UserIllegalArgumentException.class)
	public ResponseEntity<Map<String, Object>> handleIllegalArgumentException(UserIllegalArgumentException ex,
			HttpServletRequest request) {
		Map<String, Object> body = new HashMap<>();
		body.put("type", "about:blank");
		body.put("title", ex.getTitle());
		body.put("status", ex.getStatus());
		body.put("detail", ex.getMessage());
		String instance = request.getRequestURI();
		body.put("instance", instance);

		return ResponseEntity.status(ex.getStatus()).body(body);
	}

	@ExceptionHandler(UserBadCredential.class)
	public ResponseEntity<Map<String, Object>> handleBadCredentiaException(UserBadCredential ex,
			HttpServletRequest request) {
		Map<String, Object> body = new HashMap<>();
		body.put("type", "about:blank");
		body.put("title", ex.getTitle());
		body.put("status", ex.getStatus());
		body.put("detail", ex.getMessage());

		String instance = request.getRequestURI();
		body.put("instance", instance);

		return ResponseEntity.status(ex.getStatus()).body(body);
	}

	@ExceptionHandler(UserBadRequest.class)
	public ResponseEntity<Map<String, Object>> handleBadRequestException(UserBadRequest ex) {
		Map<String, Object> body = new HashMap<>();
		body.put("type", "about:blank");
		body.put("title", ex.getTitle());
		body.put("status", ex.getStatus());
		body.put("detail", ex.getMessage());
		body.put("instance", "/api/auth/signin");
		return ResponseEntity.status(ex.getStatus()).body(body);
	}

	/** Everything else. The body stays plain application/json, because the mobile app does not read problem+json. */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<Map<String, Object>> handleOtherExceptions(Exception exception, HttpServletRequest request) {
		Throwable ex = exception;
		// The services wrap the real cause in plain RuntimeExceptions.
		while (ex.getClass() == RuntimeException.class && ex.getCause() != null) {
			ex = ex.getCause();
		}

		HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
		String detail = "Something went wrong. Please try again.";
		if (ex instanceof MissingPathVariableException) {
			// An ID in the path that Spring Data could not turn into a record.
			status = HttpStatus.NOT_FOUND;
			detail = "The requested record was not found.";
		} else if (ex instanceof MaxUploadSizeExceededException) {
			status = HttpStatus.PAYLOAD_TOO_LARGE;
			detail = "The image is larger than 5 MB.";
		} else if (ex instanceof ErrorResponse response) {
			status = response.getStatusCode();
			detail = response.getBody().getDetail();
		} else if (ex instanceof IllegalArgumentException) {
			status = HttpStatus.BAD_REQUEST;
			detail = ex.getMessage();
		} else if (ex instanceof HttpMessageNotReadableException || ex instanceof TypeMismatchException
				|| ex instanceof PropertyReferenceException) {
			status = HttpStatus.BAD_REQUEST;
			detail = "The request contains a value that is not valid.";
		} else if (ex instanceof OptimisticLockingFailureException) {
			status = HttpStatus.CONFLICT;
			detail = "This was changed by someone else at the same moment. Load it again.";
		} else if (ex instanceof DataIntegrityViolationException) {
			// 1048 is MariaDB's "column cannot be null".
			boolean conflict = ex.getCause() instanceof ConstraintViolationException violation
					&& violation.getErrorCode() != 1048;
			status = conflict ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
			detail = conflict ? "This conflicts with a record that already exists or is still in use."
					: "A value is missing or too long.";
		}

		if (status.is5xxServerError()) {
			logger.error("Unhandled error on {} {}", request.getMethod(), request.getRequestURI(), exception);
		}

		HttpStatus known = HttpStatus.resolve(status.value());
		Map<String, Object> body = new HashMap<>();
		body.put("type", "about:blank");
		body.put("title", known == null ? "Error" : known.getReasonPhrase());
		body.put("status", status.value());
		body.put("detail", detail);
		body.put("instance", request.getRequestURI());
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
	}

}
