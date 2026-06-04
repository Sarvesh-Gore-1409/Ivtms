package com.ivtms.entity;

public final class NotificationTitleSupport {

    private NotificationTitleSupport() {
    }

    public static String derive(String type, String message) {
        if (type != null && !type.isBlank()) {
            return humanizeType(type);
        }
        if (message != null && !message.isBlank()) {
            return truncate(message, 255);
        }
        return "Notification";
    }

    private static String humanizeType(String type) {
        String normalized = type.trim().replace('_', ' ').toLowerCase();
        if (normalized.isEmpty()) {
            return "Notification";
        }
        return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
    }

    private static String truncate(String value, int maxLen) {
        if (value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen - 3) + "...";
    }
}
