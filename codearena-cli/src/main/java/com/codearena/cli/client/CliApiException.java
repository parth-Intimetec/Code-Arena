package com.codearena.cli.client;

public class CliApiException extends RuntimeException {

    private final int statusCode;
    private final String title;
    private final String detail;
    private final String errorCode;
    private final boolean networkError;

    private CliApiException(Details details) {
        super(details.detail().isBlank() ? details.title() : details.detail());
        this.statusCode = details.statusCode();
        this.title = details.title();
        this.detail = details.detail();
        this.errorCode = details.errorCode();
        this.networkError = details.networkError();
    }

    public static CliApiException fromProblem(
            int statusCode, String title, String detail, String errorCode) {
        return new CliApiException(new Details(statusCode, title, detail, errorCode, false));
    }

    public static CliApiException network(String baseUrl, String reason) {
        String message = "Cannot reach server at " + baseUrl + " (" + reason + ")";
        return new CliApiException(new Details(0, "Network Error", message, "NETWORK_ERROR", true));
    }

    private record Details(
            int statusCode, String title, String detail, String errorCode, boolean networkError) {}

    public int statusCode() {
        return statusCode;
    }

    public String title() {
        return title;
    }

    public String detail() {
        return detail;
    }

    public String errorCode() {
        return errorCode;
    }

    public boolean isAuthOrNetworkError() {
        return networkError || statusCode == 401;
    }

    public String toFriendlyMessage() {
        if (networkError) {
            return "[NETWORK ERROR] " + detail;
        }
        String codePart = errorCode.isBlank() ? "" : " [" + errorCode + "]";
        String label = title.isBlank() ? "Request Failed" : title;
        String message = detail.isBlank() ? label : detail;
        return "[HTTP " + statusCode + "]" + codePart + " " + label + ": " + message;
    }
}
