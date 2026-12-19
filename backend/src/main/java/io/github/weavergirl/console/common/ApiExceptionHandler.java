package io.github.weavergirl.console.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns a thrown failure into one JSON envelope, so a browser can rely on the shape. */
@RestControllerAdvice
public class ApiExceptionHandler {

  @ExceptionHandler(ApiException.class)
  public ResponseEntity<Map<String, Object>> api(ApiException failure) {
    return ResponseEntity.status(failure.status()).body(envelope(failure));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<Map<String, Object>> badArgument(IllegalArgumentException failure) {
    return ResponseEntity.badRequest().body(envelope(ApiException.badRequest(failure.getMessage())));
  }

  @ExceptionHandler(IllegalStateException.class)
  public ResponseEntity<Map<String, Object>> refused(IllegalStateException failure) {
    return ResponseEntity.status(409)
        .body(envelope(new ApiException(409, "CONFLICT", failure.getMessage())));
  }

  private static Map<String, Object> envelope(ApiException failure) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("error", failure.getMessage() == null ? "failed" : failure.getMessage());
    if (failure.code() != null) {
      body.put("code", failure.code());
    }
    return body;
  }
}
