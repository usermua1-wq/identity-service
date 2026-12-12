package com.devteria.identity_service.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * A session with its attendance list. canMark: the caller may save attendance now. editableUntil: when the
 * teacher's edit window ends (BR-05). seats: the room's capacity.
 */
public record SessionDetailDTO(SessionDTO session, List<RosterEntryDTO> roster, boolean canMark,
                               Instant editableUntil, int seats) {
}
