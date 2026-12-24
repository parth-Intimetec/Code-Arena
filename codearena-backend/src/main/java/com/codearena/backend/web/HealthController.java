package com.codearena.backend.web;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.common.HealthResponse;
import com.codearena.domain.port.ClockPort;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final ClockPort clockPort;
    private final DataSource dataSource;
    private final String databaseMode;

    public HealthController(
            ClockPort clockPort,
            DataSource dataSource,
            @Value("${codearena.database.mode:local}") String databaseMode) {
        this.clockPort = clockPort;
        this.dataSource = dataSource;
        this.databaseMode = databaseMode;
    }

    @GetMapping(ApiRoutes.HEALTH)
    public ResponseEntity<HealthResponse> health() {
        boolean dbHealthy = isDatabaseHealthy();
        String status = dbHealthy ? "UP" : "DOWN";
        HttpStatus httpStatus = dbHealthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        HealthResponse body =
                new HealthResponse(status, "codearena-backend", databaseMode, clockPort.now());
        return ResponseEntity.status(httpStatus).body(body);
    }

    private boolean isDatabaseHealthy() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException ignored) {
            return false;
        }
    }
}
