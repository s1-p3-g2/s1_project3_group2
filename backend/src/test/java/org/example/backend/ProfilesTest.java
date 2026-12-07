package org.example.backend;


import static org.assertj.core.api.Assertions.assertThat;

import org.example.backend.auth.TestAuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
class ProductionProfileTest {

  @Autowired
  ApplicationContext context;

  @Test
  void testAuthControllerIsAbsentOutsideE2eProfile() {
    assertThat(context.containsBean("testAuthController")).isFalse();
  }
}

@SpringBootTest
@ActiveProfiles("e2e")
class E2eProfileTest {

  @Autowired
  ApplicationContext context;

  @Test
  void testAuthControllerIsAvailableInE2eProfile() {
    assertThat(context.getBeansOfType(TestAuthController.class))
        .hasSize(1);
  }
}
