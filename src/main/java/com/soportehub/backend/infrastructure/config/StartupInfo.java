package com.soportehub.backend.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Muestra en la terminal la dirección para abrir la aplicación. */
@Component
public class StartupInfo {

  private static final Logger log = LoggerFactory.getLogger(StartupInfo.class);

  @EventListener(ApplicationReadyEvent.class)
  public void onReady(ApplicationReadyEvent event) {
    String port = event.getApplicationContext().getEnvironment().getProperty("server.port", "8081");
    log.info("SoporteHub listo -> http://localhost:{}/login", port);
  }
}