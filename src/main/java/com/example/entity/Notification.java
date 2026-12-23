package com.example.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@TableName("notification")
public class Notification {
    @TableId(type = IdType.AUTO)
    public Long id;
    @JsonIgnore
    public long userId;
    public String type;
    public Long orderId;
    public String content;
    public boolean readFlag;
    public LocalDateTime createdAt;
}
