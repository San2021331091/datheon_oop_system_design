package com.finora.service;

import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Reports which database Finora is connected to — provider, host, pooled or
 * direct mode, and schema. Credentials are never exposed.
 */
@Service
public class DatabaseStatusService {
    private final JdbcTemplate jdbc;
    public DatabaseStatusService(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
    }

    public String serverVersion() {
        try {
            return jdbc.queryForObject("show server_version", String.class);
        } catch (DataAccessException unavailable) {
            return null;
        }
    }

    /** Short generic label; the UI never names the database technology. */
    public String providerLabel() {
        return "database";
    }

    /** Generic description for Settings; no host or technology names. */
    public String description() {
        return "Secure connection";
    }
}
