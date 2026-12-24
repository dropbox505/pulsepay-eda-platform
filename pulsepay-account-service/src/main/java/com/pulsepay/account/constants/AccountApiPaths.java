package com.pulsepay.account.constants;

public final class AccountApiPaths {
    public static final String BASE = "/api/v1/account";
    public static final String BY_ID = "/{accountId}";
    public static final String BY_CUSTOMER_ID = "/customer/{customerId}";
    public static final String BALANCE = "/{accountId}/balance";
    public static final String DEBIT = "/{accountId}/balance/debit";
    public static final String CREDIT = "/{accountId}/balance/credit";
    public static final String STATUS = "/{accountId}/status";

    public static final String ACTUATOR_HEALTH = "/actuator/health";
    public static final String ACTUATOR_INFO = "/actuator/info";
    public static final String SWAGGER_UI = "/swagger-ui/**";
    public static final String SWAGGER_UI_HTML = "/swagger-ui.html";
    public static final String OPENAPI_DOCS = "/v3/api-docs/**";
    public static final String OPENAPI_YAML = "/v3/api-docs.yaml";
    public static final String ALL_PATHS = "/**";

    private AccountApiPaths() {
    }
}
