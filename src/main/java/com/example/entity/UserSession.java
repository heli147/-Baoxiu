package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("user_session")
public class UserSession {
    @TableId(type = IdType.INPUT)
    public String token;
    public Long userId;
    public LocalDateTime createdAt;
}