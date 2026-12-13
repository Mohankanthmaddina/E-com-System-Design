package com.example.buildpro.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<?> handleUserNotFoundException(UserNotFoundException ex, WebRequest request) {

        log.warn("message : User Not Found Exception, Log_Id : {}, error : {}, request : {}",
                "Exception200", ex.getMessage(), request.getDescription(false));

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("message", ex.getMessage());
        body.put("status", HttpStatus.NOT_FOUND.value());

        log.warn("message : User Not Found Response Returned, Log_Id : {}, status : {}",
                "Exception201", HttpStatus.NOT_FOUND.value());

        return new ResponseEntity<>(body, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(OTPExpiredException.class)
    public ResponseEntity<?> handleOTPExpiredException(OTPExpiredException ex, WebRequest request) {

        log.warn("message : OTP Expired Exception, Log_Id : {}, error : {}, request : {}",
                "Exception202", ex.getMessage(), request.getDescription(false));

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("message", ex.getMessage());
        body.put("status", HttpStatus.BAD_REQUEST.value());

        log.warn("message : OTP Expired Response Returned, Log_Id : {}, status : {}",
                "Exception203", HttpStatus.BAD_REQUEST.value());

        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<?> handleProductNotFoundException(ProductNotFoundException ex, WebRequest request) {

        log.warn("message : Product Not Found Exception, Log_Id : {}, error : {}, request : {}",
                "Exception204", ex.getMessage(), request.getDescription(false));

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("message", ex.getMessage());
        body.put("status", HttpStatus.NOT_FOUND.value());

        log.warn("message : Product Not Found Response Returned, Log_Id : {}, status : {}",
                "Exception205", HttpStatus.NOT_FOUND.value());

        return new ResponseEntity<>(body, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleGlobalException(Exception ex, WebRequest request) {

        log.error("message : Unhandled Global Exception, Log_Id : {}, error : {}, request : {}",
                "Exception206", ex.getMessage(), request.getDescription(false), ex);

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("message", "An error occurred: " + ex.getMessage());
        body.put("status", HttpStatus.INTERNAL_SERVER_ERROR.value());

        log.error("message : Internal Server Error Response Returned, Log_Id : {}, status : {}",
                "Exception207", HttpStatus.INTERNAL_SERVER_ERROR.value());

        return new ResponseEntity<>(body, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
