package com.devteria.identity_service.enums;

/** AD-11: who an announcement is for. ALL uses an audience; CLASS and SUBJECT a scopeRef; DEBTORS is Admin only. */
public enum AnnouncementScope {
    ALL, CLASS, SUBJECT, DEBTORS
}
