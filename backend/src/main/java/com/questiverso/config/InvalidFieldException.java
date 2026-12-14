package com.questiverso.config;

import org.springframework.http.HttpStatus;

public class InvalidFieldException extends RuntimeException {

	private final HttpStatus status;

	private final String field;

	public InvalidFieldException(HttpStatus status, String field, String message) {
		super(message);
		this.status = status;
		this.field = field;
	}

	HttpStatus getStatus() {
		return status;
	}

	String getField() {
		return field;
	}

}
