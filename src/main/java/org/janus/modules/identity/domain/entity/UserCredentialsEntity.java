package org.janus.modules.identity.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.janus.shared.domain.base.BaseEntity;

import java.util.UUID;

@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class UserCredentialsEntity extends BaseEntity {

    public static final String TABLE_NAME = "user_credentials";

    private UUID userId;
    private String passwordHash;
}
