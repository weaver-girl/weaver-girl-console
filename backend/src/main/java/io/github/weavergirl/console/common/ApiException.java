package io.github.weavergirl.console.common;

/** A failure a controller should report as a 4xx or 5xx with its message. */
public class ApiException extends RuntimeException {

  private final int status;
  private final String code;

  public ApiException(int status, String message) {
    this(status, null, message);
  }

  public ApiException(int status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }

  public int status() {
    return status;
  }

  public String code() {
    return code;
  }

  public static ApiException unauthorized(String message) {
    return new ApiException(401, "UNAUTHORIZED", message);
  }

  public static ApiException forbidden(String message) {
    return new ApiException(403, "FORBIDDEN", message);
  }

  public static ApiException badRequest(String message) {
    return new ApiException(400, "BAD_REQUEST", message);
  }

  public static ApiException notFound(String message) {
    return new ApiException(404, "NOT_FOUND", message);
  }

  public static ApiException tooManyRequests(String message) {
    return new ApiException(429, "TOO_MANY_REQUESTS", message);
  }

  public static ApiException unavailable(String code, String message) {
    return new ApiException(503, code, message);
  }
}
