package io.github.weavergirl.console.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.Map;

/** The one JSON mapping the console uses, so every endpoint renders the same way. */
public final class Json {

  private static final ObjectMapper MAPPER =
      new ObjectMapper().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

  private Json() {}

  public static Map<String, Object> parseObject(String json) {
    try {
      return MAPPER.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
    } catch (com.fasterxml.jackson.core.JsonProcessingException bad) {
      throw new IllegalArgumentException("not a JSON object", bad);
    }
  }

  public static String write(Object value) {
    try {
      return MAPPER.writeValueAsString(value);
    } catch (com.fasterxml.jackson.core.JsonProcessingException bad) {
      throw new IllegalArgumentException("could not write JSON", bad);
    }
  }

  public static <T> T parse(String json, Class<T> type) {
    try {
      return MAPPER.readValue(json, type);
    } catch (com.fasterxml.jackson.core.JsonProcessingException bad) {
      throw new IllegalArgumentException("not the expected JSON shape", bad);
    }
  }

  /** The shared mapper, for a Spring controller that needs to bind a body by hand. */
  public static ObjectMapper mapper() {
    return MAPPER;
  }
}
