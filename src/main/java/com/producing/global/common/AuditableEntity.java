package com.producing.global.common;

import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import java.time.Instant;
import org.springframework.data.annotation.LastModifiedDate;


@MappedSuperclass
@Getter
public abstract class AuditableEntity extends BaseEntity {

    @LastModifiedDate
    private Instant updatedAt;
    
}