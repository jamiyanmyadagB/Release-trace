package com.releasetrace.integration.github;

public class WebhookPublishException extends RuntimeException {
    public WebhookPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
