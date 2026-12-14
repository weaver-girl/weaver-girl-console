package io.github.weavergirl.console.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the single-page app from {@code static/} and forwards unknown non-API paths to
 * {@code index.html}, so the browser router's routes work on a deep link.
 */
@Configuration
public class SpaFallbackConfig implements WebMvcConfigurer {

  @Override
  public void addViewControllers(ViewControllerRegistry registry) {
    registry.addViewController("/{path:[^\\.]*}").setViewName("forward:/index.html");
    registry.addViewController("/agents/{id}").setViewName("forward:/index.html");
  }
}
