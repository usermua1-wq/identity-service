package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Room;

public record RoomDTO(String id, String name, int capacity) {
    public static RoomDTO of(Room room) {
        return new RoomDTO(room.getId(), room.getName(), room.getCapacity());
    }
}
