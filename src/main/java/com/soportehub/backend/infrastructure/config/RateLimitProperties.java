package com.soportehub.backend.infrastructure.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Límites de peticiones (app.rate-limit.* en application.yaml). Los valores por
 * defecto son los de la guía.
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

  /**
   * Interruptor general: false apaga el límite (útil en pruebas de carga o
   * depuración).
   */
  private boolean enabled = true;
  /**
   * Sin autenticar: cuenta por dirección IP. Protege de barridos automáticos y
   * pruebas de credenciales.
   */
  private Rule ip = Rule.of(60, Duration.ofMinutes(1));
  /**
   * Autenticado: cuenta por usuario. Protege de un cliente mal programado que
   * entra en bucle.
   */
  private Rule user = Rule.of(300, Duration.ofMinutes(1));
  /**
   * Operaciones costosas (listas con SQL): cuenta aparte por usuario, con un tope
   * más bajo.
   */
  private Rule heavy = Rule.of(20, Duration.ofMinutes(1));

  public static class Rule {
    private int maxRequests;
    private Duration window;

    public Rule() {
    }

    public static Rule of(int maxRequests, Duration window) {
      Rule rule = new Rule();
      rule.maxRequests = maxRequests;
      rule.window = window;
      return rule;
    }

    public int getMaxRequests() {
      return maxRequests;
    }

    public void setMaxRequests(int maxRequests) {
      this.maxRequests = maxRequests;
    }

    public Duration getWindow() {
      return window;
    }

    public void setWindow(Duration window) {
      this.window = window;
    }
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public Rule getIp() {
    return ip;
  }

  public void setIp(Rule ip) {
    this.ip = ip;
  }

  public Rule getUser() {
    return user;
  }

  public void setUser(Rule user) {
    this.user = user;
  }

  public Rule getHeavy() {
    return heavy;
  }

  public void setHeavy(Rule heavy) {
    this.heavy = heavy;
  }
}
