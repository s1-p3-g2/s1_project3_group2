package org.example.backend;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

// This config is used just to make sure both profiles are not running at same time
@Configuration
public class ProfileCheckConfig {

  private final Environment environment;

  public ProfileCheckConfig(Environment environment) {
    this.environment = environment;
  }

  @PostConstruct
  void rejectUnsafeProfileCombination() {
    boolean e2e = environment.acceptsProfiles(Profiles.of("e2e"));
    boolean prod = environment.acceptsProfiles(Profiles.of("prod"));

    if (e2e && prod) {
      throw new IllegalStateException(
          "The e2e profile must never run with the prod profile");
    }
  }
}