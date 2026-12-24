package com.codearena.contracts;

public final class ApiRoutes {

    public static final String HEALTH = "/api/health";
    public static final String AUTH = "/api/auth";
    public static final String AUTH_REGISTER = AUTH + "/register";
    public static final String AUTH_LOGIN = AUTH + "/login";
    public static final String AUTH_REFRESH = AUTH + "/refresh";
    public static final String AUTH_LOGOUT = AUTH + "/logout";
    public static final String USERS_ME = "/api/users/me";
    public static final String USERS_ME_PROGRESS = USERS_ME + "/progress";
    public static final String USERS_ME_RECOMMENDATIONS = USERS_ME + "/recommendations";
    public static final String LEADERBOARD = "/api/leaderboard";
    public static final String ADMIN = "/api/admin";
    public static final String ADMIN_USERS = ADMIN + "/users";
    public static final String ADMIN_AUDIT_LOGS = ADMIN + "/audit-logs";
    public static final String ADMIN_QUALITY_RULES = ADMIN + "/quality-rules";
    public static final String ADMIN_AI_STATUS = ADMIN + "/ai/status";
    public static final String TOPICS = "/api/topics";
    public static final String PROBLEMS = "/api/problems";
    public static final String PROBLEMS_RANDOM = PROBLEMS + "/random";
    public static final String AUTHOR = "/api/author";
    public static final String AUTHOR_TOPICS = AUTHOR + "/topics";
    public static final String AUTHOR_PROBLEMS = AUTHOR + "/problems";
    public static final String SUBMISSIONS = "/api/submissions";
    public static final String SUBMISSIONS_UPLOAD = SUBMISSIONS + "/upload";

    private ApiRoutes() {}
}
