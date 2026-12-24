package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@TableName("app_user")
public class AppUser {
    @TableId(type = IdType.AUTO)
    public Long id;
    public String username;
    @JsonIgnore
    public String passwordHash;
    public String role;
    public String displayName;
    public Boolean enabled;
    public Boolean onDuty;
    public String skillNote;
    public LocalDateTime createdAt;
}
