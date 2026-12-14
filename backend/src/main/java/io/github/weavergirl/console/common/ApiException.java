package io.github.weavergirl.console.common;

/** A failure a controller should report as a 4xx or 5xx with its message. */
public class ApiException extends RuntimeException {

  private final int status;

  public ApiException(int status, String message) {
    super(message);
    this.status = status;
  }

  public int status() {
    return status;
  }
}
