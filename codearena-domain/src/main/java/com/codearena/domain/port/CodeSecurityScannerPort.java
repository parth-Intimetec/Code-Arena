package com.codearena.domain.port;

public interface CodeSecurityScannerPort {

    void scanOrThrow(String sourceCode);
}
