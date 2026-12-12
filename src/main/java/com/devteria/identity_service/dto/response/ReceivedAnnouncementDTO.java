package com.devteria.identity_service.dto.response;

import java.time.Instant;

/** PH-09: an announcement in the recipient's notification center. */
public record ReceivedAnnouncementDTO(String id, String title, String content, String attachment, String senderName,
                                      String scopeName, boolean requireAck, Instant sentAt, Instant readAt,
                                      Instant ackAt) {
}
