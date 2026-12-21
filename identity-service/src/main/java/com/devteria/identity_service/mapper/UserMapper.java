package com.devteria.identity_service.mapper;

import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {
    UserDTO toUserDTO(User user);
}
